package com.mesatech.solicitudes.listener;

import com.mesatech.solicitudes.dto.CategoriaCreadaEvento;
import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.service.CategoriaLocalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor de la cola de categorias.
 *
 * El modo de confirmacion es AUTO (ver application.properties): Spring AMQP
 * envia el ack SOLO si este metodo termina sin excepcion, es decir, despues de
 * que la copia quedo escrita en RDS Solicitudes. Si el guardado falla, la
 * excepcion se propaga y el mensaje vuelve a la cola.
 */
@Component
public class CategoriaListener {

    private static final Logger log = LoggerFactory.getLogger(CategoriaListener.class);

    private final CategoriaLocalService categorias;

    public CategoriaListener(CategoriaLocalService categorias) {
        this.categorias = categorias;
    }

    @RabbitListener(queues = "${app.rabbitmq.queue}")
    public void consumirCategoriaCreada(CategoriaCreadaEvento evento) {

        log.info("Evento recibido   eventId={}  tipo={}  categoriaId={}  nombre={}",
                evento.eventId(), evento.tipoEvento(), evento.categoriaId(), evento.nombre());

        CategoriaLocal copia = categorias.guardar(evento);

        log.info("Copia local persistida en RDS Solicitudes  categoriaId={}  eventId={}  recibidoEn={}",
                copia.getCategoriaId(), copia.getEventId(), copia.getRecibidoEn());
    }
}
