package com.mesatech.catalogo.publisher;

import com.mesatech.catalogo.dto.CategoriaCreadaEvento;
import com.mesatech.catalogo.model.Categoria;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Publica el evento de categoria creada y ESPERA la confirmacion del broker.
 *
 * Dos garantias distintas, que conviene no confundir en la defensa:
 *   - confirm  : RabbitMQ acepto el mensaje y lo persistio.
 *   - returned : el exchange NO encontro cola para la routing key (mandatory).
 * Ninguna de las dos acredita que el consumidor haya escrito en su RDS.
 */
@Component
public class CategoriaPublisher {

    private static final Logger log = LoggerFactory.getLogger(CategoriaPublisher.class);
    private static final long ESPERA_CONFIRMACION_SEGUNDOS = 10;

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.routing-key}")
    private String routingKey;

    public CategoriaPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /** @return el eventId publicado, para dejarlo trazado en la respuesta HTTP y en los logs. */
    public String publicarCategoriaCreada(Categoria categoria) {

        CategoriaCreadaEvento evento = new CategoriaCreadaEvento(
                UUID.randomUUID().toString(),
                CategoriaCreadaEvento.TIPO_CATEGORIA_CREADA,
                Instant.now(),
                categoria.getId(),
                categoria.getNombre(),
                categoria.getDescripcion(),
                categoria.isActiva());

        CorrelationData correlacion = new CorrelationData(evento.eventId());

        rabbitTemplate.convertAndSend(exchange, routingKey, evento, mensaje -> {
            mensaje.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            mensaje.getMessageProperties().setMessageId(evento.eventId());
            mensaje.getMessageProperties().setContentType("application/json");
            return mensaje;
        }, correlacion);

        try {
            CorrelationData.Confirm confirmacion =
                    correlacion.getFuture().get(ESPERA_CONFIRMACION_SEGUNDOS, TimeUnit.SECONDS);

            if (confirmacion == null || !confirmacion.isAck()) {
                throw new AmqpException("RabbitMQ no confirmo la publicacion: "
                        + (confirmacion == null ? "sin respuesta" : confirmacion.getReason()));
            }

            if (correlacion.getReturned() != null) {
                throw new AmqpException("El exchange " + exchange
                        + " no encontro una cola para la routing key " + routingKey);
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Se interrumpio la espera de confirmacion", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AmqpException("No se pudo confirmar la publicacion en RabbitMQ", e);
        }

        log.info("Evento publicado  eventId={}  tipo={}  categoriaId={}  exchange={}  routingKey={}",
                evento.eventId(), evento.tipoEvento(), evento.categoriaId(), exchange, routingKey);

        return evento.eventId();
    }
}
