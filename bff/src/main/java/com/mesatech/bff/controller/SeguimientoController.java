package com.mesatech.bff.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.mesatech.bff.client.CatalogoClient;
import com.mesatech.bff.client.SolicitudesClient;
import com.mesatech.bff.security.Permisos;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * EP3: GET /v1/seguimiento
 *
 * Reune lo que las reglas de negocio escribieron en los DOS RDS despues de
 * consumir sus eventos de Kafka. El frontend lo usa para mostrar, por cada
 * evento, en que topico y particion llego, con que offset y con que key, y
 * que decidio la regla.
 *
 * Importante: cada bloque lo responde el microservicio PROPIETARIO del dato.
 * El BFF no consulta ninguna base de datos, solo compone las dos respuestas.
 * Si un microservicio no responde, su bloque viene vacio y el resto se muestra
 * igual: el panel es de operacion y no debe caerse entero por un servicio.
 */
@RestController
@RequestMapping("/v1/seguimiento")
public class SeguimientoController {

    private final SolicitudesClient solicitudes;
    private final CatalogoClient catalogo;

    public SeguimientoController(SolicitudesClient solicitudes, CatalogoClient catalogo) {
        this.solicitudes = solicitudes;
        this.catalogo = catalogo;
    }

    @GetMapping
    @PreAuthorize(Permisos.SOLICITUDES_GESTION)
    public Map<String, Object> seguimiento(@RequestParam(defaultValue = "20") int limite) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("solicitudes", opcional(() -> solicitudes.seguimientoReciente(limite)));
        r.put("prioridades", opcional(() -> catalogo.seguimientoReciente(limite)));
        r.put("consumoSolicitudes", opcional(solicitudes::consumo));
        r.put("consumoCatalogo", opcional(catalogo::consumo));
        return r;
    }

    private static JsonNode opcional(java.util.function.Supplier<JsonNode> llamada) {
        try {
            return llamada.get();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
