package com.mesatech.solicitudes.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesatech.solicitudes.kafka.Topicos;
import com.mesatech.solicitudes.log.LogOperativo;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.KafkaListenerConfigurer;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.KafkaListenerEndpointRegistrar;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJsonMessageConverter;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.validation.BindingResult;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Consumo, validacion y tratamiento de los rechazos.
 *
 * Dos clases de fallo, tratadas distinto a proposito:
 *
 *  - Dato invalido (no respeta el contrato): NO se reintenta. Reintentar un
 *    payload invalido no lo mejora, solo genera un bucle. Va directo al topico
 *    de rechazos con su campo y su motivo, y no produce escritura de negocio.
 *
 *  - Fallo transitorio (la base no responde): reintento acotado, dos intentos
 *    separados por dos segundos. Si persiste, tambien al topico de rechazos,
 *    pero con un motivo distinto.
 */
@Configuration
@EnableKafka
public class KafkaConsumoConfig implements KafkaListenerConfigurer {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrap;

    /** Concurrencia del listener. Se compara 1 contra 3 en la prueba de lag. */
    @Value("${app.kafka.concurrencia:1}")
    private int concurrencia;

    private final LogOperativo logOp;

    /**
     * Validador propio del contenedor de listeners.
     *
     * Se construye aqui y NO se expone como @Bean: declararlo como bean en esta
     * misma clase crea un ciclo, porque la clase tendria que inyectarse a si
     * misma para configurarlo. Solo lo usa el registrar de @KafkaListener.
     */
    private final LocalValidatorFactoryBean validador = new LocalValidatorFactoryBean();

    public KafkaConsumoConfig(LogOperativo logOp) {
        this.logOp = logOp;
    }

    /** Activa @Valid sobre el DTO tipado que recibe el listener. */
    @Override
    public void configureKafkaListeners(KafkaListenerEndpointRegistrar registrar) {
        validador.afterPropertiesSet();
        registrar.setValidator(validador);
    }

    @Bean
    public ConsumerFactory<String, String> consumidorFactory() {
        Map<String, Object> cfg = new HashMap<>();
        cfg.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
        cfg.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        cfg.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        cfg.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        // Los offsets los confirma Spring despues de que el metodo termina bien
        cfg.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        cfg.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 50);
        return new DefaultKafkaConsumerFactory<>(cfg);
    }

    /** Convierte el JSON del topico al DTO tipado del metodo del listener. */
    @Bean
    public RecordMessageConverter conversorJson(ObjectMapper mapper) {
        return new StringJsonMessageConverter(mapper);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
            ConsumerFactory<String, String> cf,
            RecordMessageConverter conversor,
            DefaultErrorHandler manejadorDeError) {

        ConcurrentKafkaListenerContainerFactory<String, String> f =
                new ConcurrentKafkaListenerContainerFactory<>();
        f.setConsumerFactory(cf);
        f.setRecordMessageConverter(conversor);
        f.setCommonErrorHandler(manejadorDeError);
        f.setConcurrency(concurrencia);
        f.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        return f;
    }

    @Bean
    public DefaultErrorHandler manejadorDeError(KafkaTemplate<String, Object> plantilla) {

        // Los rechazos van siempre al mismo topico, conservando la key original:
        // particion -1 deja que el particionador la calcule desde esa key.
        DeadLetterPublishingRecoverer aRechazados = new DeadLetterPublishingRecoverer(
                plantilla, (registro, ex) -> new TopicPartition(Topicos.RECHAZADOS, -1));

        DefaultErrorHandler manejador = new DefaultErrorHandler(
                (registro, ex) -> {
                    registrarRechazo(registro, ex);
                    aRechazados.accept(registro, ex);
                },
                new FixedBackOff(2000L, 2L));   // reintento acotado: 2 intentos cada 2 s

        // Un dato invalido no se reintenta nunca
        manejador.addNotRetryableExceptions(
                MethodArgumentNotValidException.class,
                MessageConversionException.class,
                DeserializationException.class);

        return manejador;
    }

    /**
     * Extrae el campo y el motivo para que produccion pueda diagnosticar.
     *
     * OJO con la clase: la validacion de un @Payload lanza la
     * MethodArgumentNotValidException de org.springframework.messaging, NO la
     * de org.springframework.web.bind. Son clases distintas con el mismo
     * nombre simple, y confundirlas deja el campo sin identificar.
     */
    private void registrarRechazo(ConsumerRecord<?, ?> r, Exception ex) {
        String campo = "(no determinado)";
        String motivo = "no se pudo procesar el mensaje";

        Throwable causa = ex;
        while (causa != null) {
            if (causa instanceof MethodArgumentNotValidException manv) {
                BindingResult br = manv.getBindingResult();
                if (br != null && br.getFieldError() != null) {
                    campo = br.getFieldError().getField();
                    motivo = br.getFieldError().getDefaultMessage();
                    if (br.getFieldErrorCount() > 1) {
                        motivo = motivo + " (y " + (br.getFieldErrorCount() - 1) + " campo(s) mas)";
                    }
                } else {
                    campo = "(payload)";
                    motivo = "el evento no cumple el contrato";
                }
                break;
            }
            if (causa instanceof MessageConversionException) {
                campo = "(payload)";
                motivo = "el JSON no corresponde al contrato del evento";
                break;
            }
            causa = causa.getCause();
        }

        logOp.rechazo("consumidor", r.topic(), r.partition(), r.offset(),
                      String.valueOf(r.key()), eventIdDe(r), campo, motivo);
    }

    /** Lee el eventId del payload crudo sin depender de que el DTO sea valido. */
    private String eventIdDe(ConsumerRecord<?, ?> r) {
        if (r.value() == null) return "(desconocido)";
        String s = r.value().toString();
        int i = s.indexOf("\"eventId\"");
        if (i < 0) return "(desconocido)";
        int ini = s.indexOf('"', s.indexOf(':', i)) + 1;
        int fin = s.indexOf('"', ini);
        return (ini > 0 && fin > ini) ? s.substring(ini, fin) : "(desconocido)";
    }
}
