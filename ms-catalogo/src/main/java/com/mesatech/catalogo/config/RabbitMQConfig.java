package com.mesatech.catalogo.config;

import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.databind.SerializationFeature;

/**
 * Serializa el evento como JSON antes de publicarlo.
 *
 * NOTA: el laboratorio de la asignatura usa JacksonJsonMessageConverter, que
 * pertenece a Jackson 3 (Spring Boot 4). Este proyecto corre sobre Spring Boot
 * 3.3.5, donde la clase equivalente es Jackson2JsonMessageConverter.
 *
 * El exchange, la cola y el binding se declaran en el panel de RabbitMQ (o con
 * el archivo de definiciones), no desde la aplicacion: asi el usuario de la
 * aplicacion no necesita permisos para crear recursos en el broker.
 */
@Configuration
public class RabbitMQConfig {

    @Bean
    public MessageConverter jsonMessageConverter() {
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(mapper);
    }
}
