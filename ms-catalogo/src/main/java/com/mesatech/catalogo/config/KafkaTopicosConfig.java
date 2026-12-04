package com.mesatech.catalogo.config;

import com.mesatech.catalogo.kafka.Topicos;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Topologia declarada tambien desde la aplicacion: tres particiones. */
@Configuration
public class KafkaTopicosConfig {

    private static final int PARTICIONES = 3;
    private static final short REPLICAS = 1;

    @Bean
    NewTopic topicoCatalogoPrioridad() {
        return TopicBuilder.name(Topicos.PRIORIDAD).partitions(PARTICIONES).replicas(REPLICAS).build();
    }

    @Bean
    NewTopic topicoEventosRechazadosCatalogo() {
        return TopicBuilder.name(Topicos.RECHAZADOS).partitions(PARTICIONES).replicas(REPLICAS).build();
    }
}
