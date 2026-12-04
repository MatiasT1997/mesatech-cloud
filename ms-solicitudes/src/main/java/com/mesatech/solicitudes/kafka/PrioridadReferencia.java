package com.mesatech.solicitudes.kafka;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tabla de referencia local de prioridades.
 *
 * El evento de creacion debe llevar el nombre y el nivel de la prioridad
 * porque el consumidor aplica la regla sin poder consultar el RDS de Catalogo.
 * Este microservicio no es dueno del catalogo de prioridades, asi que resuelve
 * esos datos con una tabla de referencia declarada en configuracion.
 *
 * Replicar el catalogo de prioridades por evento, como ya se hace con las
 * categorias en la EP2, es la evolucion natural y queda documentada como
 * mejora futura.
 */
@Component
public class PrioridadReferencia {

    public record Prioridad(String nombre, int nivel) {}

    private final Map<Long, Prioridad> tabla = new LinkedHashMap<>();

    public PrioridadReferencia(@Value("${app.prioridades:1:Critica:1,2:Alta:2,3:Media:3,4:Baja:4}") String config) {
        for (String entrada : config.split(",")) {
            String[] p = entrada.trim().split(":");
            if (p.length == 3) {
                tabla.put(Long.valueOf(p[0].trim()), new Prioridad(p[1].trim(), Integer.parseInt(p[2].trim())));
            }
        }
    }

    /** Si la prioridad no esta en la tabla se asume nivel normal, nunca preferente. */
    public Prioridad de(Long prioridadId) {
        return tabla.getOrDefault(prioridadId, new Prioridad("Desconocida", 9));
    }
}
