package com.mesatech.catalogo.kafka;

import com.mesatech.catalogo.dto.eventos.PrioridadRenombradaEvento;
import com.mesatech.catalogo.log.LogOperativo;
import com.mesatech.catalogo.model.Prioridad;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Publica el renombre de una prioridad y espera la confirmacion del broker.
 * La key es el id de la prioridad, de modo que todos sus cambios caen en la
 * misma particion y mantienen el orden.
 */
@Component
public class PrioridadEventoProducer {

    private static final Logger log = LoggerFactory.getLogger(PrioridadEventoProducer.class);
    private static final long ESPERA_SEGUNDOS = 10;
    private static final String ORIGEN = "ms-catalogo";

    private final KafkaTemplate<String, Object> kafka;
    private final LogOperativo logOp;

    public PrioridadEventoProducer(KafkaTemplate<String, Object> kafka, LogOperativo logOp) {
        this.kafka = kafka;
        this.logOp = logOp;
    }

    public String publicarRenombre(Prioridad p, String nombreAnterior, String usuarioId) {

        PrioridadRenombradaEvento evento = new PrioridadRenombradaEvento(
                UUID.randomUUID().toString(),
                PrioridadRenombradaEvento.TIPO,
                Instant.now(),
                ORIGEN,
                p.getId(),
                nombreAnterior,
                p.getNombre(),
                p.getNivel(),
                usuarioId == null ? "sistema" : usuarioId);

        String key = String.valueOf(p.getId());

        try {
            SendResult<String, Object> r =
                    kafka.send(Topicos.PRIORIDAD, key, evento).get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);

            int particion = r.getRecordMetadata().partition();
            long offset   = r.getRecordMetadata().offset();

            logOp.produccion("ENVIADO", Topicos.PRIORIDAD, particion, offset, key,
                             evento.eventId(), "confirmado por el broker");
            log.info("Evento publicado  topico={}  particion={}  offset={}  key={}  eventId={}",
                     Topicos.PRIORIDAD, particion, offset, key, evento.eventId());
            return evento.eventId();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logOp.produccion("FALLO_ENVIO", Topicos.PRIORIDAD, null, null, key,
                             evento.eventId(), "espera interrumpida");
            throw new IllegalStateException("Se interrumpio la espera de confirmacion de Kafka", e);
        } catch (Exception e) {
            logOp.produccion("FALLO_ENVIO", Topicos.PRIORIDAD, null, null, key,
                             evento.eventId(), e.getClass().getSimpleName());
            throw new IllegalStateException(
                    "El evento " + evento.eventId() + " no pudo confirmarse en Kafka. El cambio "
                    + "de nombre SI quedo guardado en RDS Catalogo.", e);
        }
    }
}
