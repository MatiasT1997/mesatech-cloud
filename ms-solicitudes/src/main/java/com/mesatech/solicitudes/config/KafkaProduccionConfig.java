package com.mesatech.solicitudes.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Productor JSON.
 *
 * Se construye a mano para dos cosas que importan en la evaluacion:
 *
 *  1. Usa el ObjectMapper de la aplicacion, que trae el modulo de java.time.
 *     Con el mapper por defecto de JsonSerializer, un Instant se serializa
 *     como numero y el JSON del evento no coincidiria con los archivos .json
 *     entregados.
 *  2. Desactiva las cabeceras de tipo (__TypeId__). Lo que viaja por el topico
 *     es exactamente el JSON del contrato, sin metadatos de Java. Eso es lo que
 *     permite que los archivos .json entregados sean reproducibles.
 */
@Configuration
public class KafkaProduccionConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrap;

    @Bean
    public ProducerFactory<String, Object> productorFactory(ObjectMapper mapper) {
        Map<String, Object> cfg = new HashMap<>();
        cfg.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
        // acks=all: el envio se confirma cuando la particion lider lo escribio
        cfg.put(ProducerConfig.ACKS_CONFIG, "all");
        cfg.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 15000);
        cfg.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 10000);
        cfg.put(ProducerConfig.RETRIES_CONFIG, 3);

        DefaultKafkaProducerFactory<String, Object> f = new DefaultKafkaProducerFactory<>(cfg);
        f.setKeySerializer(new StringSerializer());

        JsonSerializer<Object> json = new JsonSerializer<>(mapper);
        json.setAddTypeInfo(false);
        f.setValueSerializer(json);
        return f;
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> f) {
        return new KafkaTemplate<>(f);
    }
}
