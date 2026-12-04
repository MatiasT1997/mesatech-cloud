package com.mesatech.solicitudes.config;

import com.mesatech.solicitudes.kafka.Topicos;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declaracion explicita de la topologia. Los topicos tambien se crean con
 * crear-topicos.sh en el broker; tenerlos aqui garantiza que el numero de
 * particiones sea el mismo en cualquier entorno donde se despliegue.
 *
 * TRES particiones por topico, como exige la evaluacion. Replicacion 1 porque
 * el laboratorio tiene un unico broker, y asi queda documentado.
 */
@Configuration
public class KafkaTopicosConfig {

    private static final int PARTICIONES = 3;
    private static final short REPLICAS = 1;

    @Bean
    NewTopic topicoSolicitudesCreadas() {
        return TopicBuilder.name(Topicos.CREADAS).partitions(PARTICIONES).replicas(REPLICAS).build();
    }

    @Bean
    NewTopic topicoSolicitudesEstado() {
        return TopicBuilder.name(Topicos.ESTADO).partitions(PARTICIONES).replicas(REPLICAS).build();
    }

    @Bean
    NewTopic topicoEventosRechazados() {
        return TopicBuilder.name(Topicos.RECHAZADOS).partitions(PARTICIONES).replicas(REPLICAS).build();
    }
}
