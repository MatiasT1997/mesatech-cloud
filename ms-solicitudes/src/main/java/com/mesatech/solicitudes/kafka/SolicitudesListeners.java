package com.mesatech.solicitudes.kafka;

import com.mesatech.solicitudes.dto.eventos.SolicitudCreadaEvento;
import com.mesatech.solicitudes.dto.eventos.SolicitudEstadoEvento;
import com.mesatech.solicitudes.log.LogOperativo;
import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import com.mesatech.solicitudes.service.SeguimientoService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumidores del dominio de solicitudes.
 *
 * El DTO llega TIPADO y anotado con @Valid: la validacion del payload ocurre
 * ANTES de aplicar la regla. Si el evento no respeta el contrato, el metodo no
 * llega a ejecutarse, no hay escritura de negocio, y el manejador de error lo
 * envia al topico de rechazos con el campo y el motivo.
 *
 * El id del listener (creadas / estado) permite pausarlo y reanudarlo en
 * caliente, que es como se reproduce el incidente de consumer lag sin tener
 * que detener la aplicacion entera: la API sigue aceptando solicitudes y los
 * eventos se acumulan en la cola.
 */
@Component
public class SolicitudesListeners {

    private static final Logger log = LoggerFactory.getLogger(SolicitudesListeners.class);

    private final SeguimientoService seguimiento;
    private final LogOperativo logOp;

    public SolicitudesListeners(SeguimientoService seguimiento, LogOperativo logOp) {
        this.seguimiento = seguimiento;
        this.logOp = logOp;
    }

    @KafkaListener(id = "creadas",
                   topics = Topicos.CREADAS,
                   groupId = Topicos.GRUPO_CREADAS,
                   concurrency = "${app.kafka.concurrencia:1}")
    public void alCrearseUnaSolicitud(
            @Valid @Payload SolicitudCreadaEvento evento,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topico,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
            @Header(KafkaHeaders.OFFSET) long offset,
            @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key) {

        SeguimientoSolicitud r =
                seguimiento.registrarCreacion(evento, topico, particion, offset, key);

        logOp.consumo(Topicos.GRUPO_CREADAS, topico, particion, offset, key,
                      evento.eventId(), "PERSISTIDO", r.getDecision());

        log.info("Solicitud {} -> {}  (particion={} offset={} eventId={})",
                 evento.solicitudId(), r.getDecision(), particion, offset, evento.eventId());
    }

    @KafkaListener(id = "estado",
                   topics = Topicos.ESTADO,
                   groupId = Topicos.GRUPO_ESTADO,
                   concurrency = "${app.kafka.concurrencia:1}")
    public void alCambiarElEstado(
            @Valid @Payload SolicitudEstadoEvento evento,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topico,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
            @Header(KafkaHeaders.OFFSET) long offset,
            @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key) {

        SeguimientoSolicitud r =
                seguimiento.registrarCambioEstado(evento, topico, particion, offset, key);

        logOp.consumo(Topicos.GRUPO_ESTADO, topico, particion, offset, key,
                      evento.eventId(), "PERSISTIDO", r.getDecision());

        log.info("Solicitud {}  {} -> {}  = {}  (particion={} offset={} eventId={})",
                 evento.solicitudId(), evento.estadoAnterior(), evento.estadoNuevo(),
                 r.getDecision(), particion, offset, evento.eventId());
    }
}
