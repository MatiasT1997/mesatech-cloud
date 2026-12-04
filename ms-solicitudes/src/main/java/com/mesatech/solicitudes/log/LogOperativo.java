package com.mesatech.solicitudes.log;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Log operativo en formato JSON Lines, una linea por registro.
 *
 * Lo consume produccion para reconstruir un caso: con el eventId se encuentra
 * el envio del productor, el consumo y el resultado. Nunca se escriben tokens,
 * contrasenas ni datos personales: solo identificadores tecnicos.
 *
 * El logger "OPERACION" tiene su propio appender en logback-spring.xml, que
 * escribe el mensaje crudo a operacion.jsonl sin prefijos.
 */
@Component
public class LogOperativo {

    private static final Logger OPERACION = LoggerFactory.getLogger("OPERACION");
    private static final ObjectMapper JSON = new ObjectMapper();

    @Value("${spring.application.name:ms-solicitudes}")
    private String servicio;

    /** Registro del productor: envio confirmado por el broker, o fallo. */
    public void produccion(String resultado, String topico, Integer particion, Long offset,
                           String key, String eventId, String detalle) {
        escribir(resultado.startsWith("FALLO") ? "ERROR" : "INFO", "productor",
                 topico, particion, offset, key, eventId, resultado, detalle, null, null);
    }

    /** Registro del consumidor: evento persistido con su decision de negocio. */
    public void consumo(String grupo, String topico, Integer particion, Long offset,
                        String key, String eventId, String resultado, String detalle) {
        escribir("INFO", grupo, topico, particion, offset, key, eventId, resultado, detalle, null, null);
    }

    /** Registro de rechazo: identifica el campo y el motivo, sin efecto de negocio. */
    public void rechazo(String grupo, String topico, Integer particion, Long offset,
                        String key, String eventId, String campo, String motivo) {
        escribir("WARN", grupo, topico, particion, offset, key, eventId,
                 "RECHAZADO", "sin efecto de negocio", campo, motivo);
    }

    private void escribir(String nivel, String grupo, String topico, Integer particion, Long offset,
                          String key, String eventId, String resultado, String detalle,
                          String campo, String motivo) {
        ObjectNode n = JSON.createObjectNode();
        n.put("ts", Instant.now().toString());
        n.put("nivel", nivel);
        n.put("servicio", servicio);
        n.put("grupo", grupo);
        n.put("topico", topico);
        if (particion != null) n.put("particion", particion); else n.putNull("particion");
        if (offset != null) n.put("offset", offset); else n.putNull("offset");
        n.put("key", key);
        n.put("eventId", eventId);
        n.put("resultado", resultado);
        if (detalle != null) n.put("detalle", detalle);
        if (campo != null) n.put("campo", campo);
        if (motivo != null) n.put("motivo", motivo);
        OPERACION.info(n.toString());
    }
}
