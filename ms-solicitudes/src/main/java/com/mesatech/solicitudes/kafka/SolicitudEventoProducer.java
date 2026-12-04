package com.mesatech.solicitudes.kafka;

import com.mesatech.solicitudes.dto.eventos.SolicitudCreadaEvento;
import com.mesatech.solicitudes.dto.eventos.SolicitudEstadoEvento;
import com.mesatech.solicitudes.log.LogOperativo;
import com.mesatech.solicitudes.model.Solicitud;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Publica los eventos de este dominio y ESPERA la confirmacion del broker.
 *
 * La key es el identificador de la solicitud. Kafka asigna particion por
 * hash(key), de modo que todos los eventos de la misma solicitud caen en la
 * misma particion y conservan el orden. Sin key, el reparto seria round robin
 * y dos cambios de estado sucesivos podrian consumirse al reves.
 */
@Component
public class SolicitudEventoProducer {

    private static final Logger log = LoggerFactory.getLogger(SolicitudEventoProducer.class);
    private static final long ESPERA_SEGUNDOS = 10;
    private static final String ORIGEN = "ms-solicitudes";

    private final KafkaTemplate<String, Object> kafka;
    private final PrioridadReferencia prioridades;
    private final LogOperativo logOp;

    public SolicitudEventoProducer(KafkaTemplate<String, Object> kafka,
                                   PrioridadReferencia prioridades,
                                   LogOperativo logOp) {
        this.kafka = kafka;
        this.prioridades = prioridades;
        this.logOp = logOp;
    }

    public String publicarCreada(Solicitud s) {
        PrioridadReferencia.Prioridad p = prioridades.de(s.getPrioridadId());
        SolicitudCreadaEvento evento = new SolicitudCreadaEvento(
                UUID.randomUUID().toString(),
                SolicitudCreadaEvento.TIPO,
                Instant.now(),
                ORIGEN,
                s.getId(),
                s.getTitulo(),
                s.getCategoriaId(),
                s.getPrioridadId(),
                p.nombre(),
                p.nivel(),
                s.getSolicitanteId());
        return enviar(Topicos.CREADAS, String.valueOf(s.getId()), evento, evento.eventId());
    }

    public String publicarCambioEstado(Solicitud s, String estadoAnterior,
                                       String comentario, String usuarioId) {
        SolicitudEstadoEvento evento = new SolicitudEstadoEvento(
                UUID.randomUUID().toString(),
                SolicitudEstadoEvento.TIPO,
                Instant.now(),
                ORIGEN,
                s.getId(),
                estadoAnterior,
                s.getEstado().name(),
                comentario,
                usuarioId);
        return enviar(Topicos.ESTADO, String.valueOf(s.getId()), evento, evento.eventId());
    }

    /**
     * Espera el acuse del broker. Con acks=all el envio se considera confirmado
     * solo cuando la particion lider lo escribio. Si no hay confirmacion, la
     * operacion de negocio YA ocurrio en RDS: se informa el fallo en el log y
     * se propaga, igual que en la EP2 con RabbitMQ.
     */
    private String enviar(String topico, String key, Object evento, String eventId) {
        try {
            SendResult<String, Object> r =
                    kafka.send(topico, key, evento).get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);

            int particion = r.getRecordMetadata().partition();
            long offset   = r.getRecordMetadata().offset();

            logOp.produccion("ENVIADO", topico, particion, offset, key, eventId, "confirmado por el broker");
            log.info("Evento publicado  topico={}  particion={}  offset={}  key={}  eventId={}",
                     topico, particion, offset, key, eventId);
            return eventId;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logOp.produccion("FALLO_ENVIO", topico, null, null, key, eventId, "espera interrumpida");
            throw new IllegalStateException("Se interrumpio la espera de confirmacion de Kafka", e);
        } catch (Exception e) {
            logOp.produccion("FALLO_ENVIO", topico, null, null, key, eventId, e.getClass().getSimpleName());
            log.error("No se pudo confirmar la publicacion  topico={}  key={}  eventId={}",
                      topico, key, eventId, e);
            throw new IllegalStateException(
                    "El evento " + eventId + " no pudo confirmarse en Kafka. La operacion si quedo "
                    + "persistida en RDS Solicitudes.", e);
        }
    }
}
