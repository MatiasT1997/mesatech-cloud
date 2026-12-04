package com.mesatech.catalogo.kafka;

import com.mesatech.catalogo.dto.eventos.PrioridadRenombradaEvento;
import com.mesatech.catalogo.log.LogOperativo;
import com.mesatech.catalogo.model.SeguimientoPrioridad;
import com.mesatech.catalogo.service.SeguimientoPrioridadService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumidor del topico de prioridades. Recibe el DTO TIPADO y lo valida con
 * @Valid antes de aplicar la regla: si el contrato no se cumple, el metodo no
 * se ejecuta y no hay escritura de negocio.
 */
@Component
public class PrioridadListener {

    private static final Logger log = LoggerFactory.getLogger(PrioridadListener.class);

    private final SeguimientoPrioridadService seguimiento;
    private final LogOperativo logOp;

    public PrioridadListener(SeguimientoPrioridadService seguimiento, LogOperativo logOp) {
        this.seguimiento = seguimiento;
        this.logOp = logOp;
    }

    @KafkaListener(id = "prioridad",
                   topics = Topicos.PRIORIDAD,
                   groupId = Topicos.GRUPO_PRIORIDAD,
                   concurrency = "${app.kafka.concurrencia:1}")
    public void alRenombrarseUnaPrioridad(
            @Valid @Payload PrioridadRenombradaEvento evento,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topico,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
            @Header(KafkaHeaders.OFFSET) long offset,
            @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key) {

        SeguimientoPrioridad r = seguimiento.registrar(evento, topico, particion, offset, key);

        logOp.consumo(Topicos.GRUPO_PRIORIDAD, topico, particion, offset, key,
                      evento.eventId(), "PERSISTIDO", r.getDecision());

        log.info("Prioridad {}  '{}' -> '{}'  = {}  (particion={} offset={} eventId={})",
                 evento.prioridadId(), evento.nombreAnterior(), evento.nombreNuevo(),
                 r.getDecision(), particion, offset, evento.eventId());
    }
}
