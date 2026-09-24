package com.mesatech.bff.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mesatech.bff.client.CatalogoClient;
import com.mesatech.bff.client.SolicitudesClient;
import com.mesatech.bff.config.MesatechProperties;
import com.mesatech.bff.security.Permisos;
import com.mesatech.bff.security.UsuarioActual;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * API v2 - GET /v2/solicitudes/mias
 *
 * Que cambio respecto de v1:
 *  - v1 devuelve un arreglo plano con categoriaId y prioridadId (solo IDs).
 *  - v2 devuelve un objeto con "resumen" (total y conteo por estado) y cada solicitud
 *    incluye los objetos "categoria" y "prioridad" (nombre, nivel, SLA) resueltos por el
 *    BFF consultando ms-catalogo. Asi el frontend no necesita cruzar datos.
 *
 * Por que se mantiene v1: el cambio de contrato (arreglo -> objeto) rompe a los clientes
 * existentes, por lo que v1 sigue publicada sin cambios mientras migran.
 */
@RestController
@RequestMapping("/v2/solicitudes")
public class SolicitudesV2Controller {

    private final SolicitudesClient solicitudes;
    private final CatalogoClient catalogo;
    private final ObjectMapper mapper;
    private final String rolPorDefecto;

    public SolicitudesV2Controller(SolicitudesClient solicitudes, CatalogoClient catalogo,
                                   ObjectMapper mapper, MesatechProperties props) {
        this.solicitudes = solicitudes;
        this.catalogo = catalogo;
        this.mapper = mapper;
        this.rolPorDefecto = props.security().rolPorDefecto();
    }

    @GetMapping("/mias")
    @PreAuthorize(Permisos.SOLICITUDES_PROPIAS)
    public JsonNode mias(@AuthenticationPrincipal Jwt jwt) {
        String userId = UsuarioActual.desde(jwt, rolPorDefecto).id();
        JsonNode lista = solicitudes.delUsuario(userId);
        JsonNode cat = catalogo.catalogo();

        Map<Long, JsonNode> categorias = indexar(cat.path("categorias"));
        Map<Long, JsonNode> prioridades = indexar(cat.path("prioridades"));
        Map<String, Integer> porEstado = new TreeMap<>();

        ArrayNode enriquecidas = mapper.createArrayNode();
        for (JsonNode s : lista) {
            ObjectNode o = ((ObjectNode) s).deepCopy();
            Long catId = s.path("categoriaId").asLong();
            Long priId = s.path("prioridadId").asLong();
            o.remove("categoriaId");
            o.remove("prioridadId");
            o.set("categoria", categorias.getOrDefault(catId, desconocido(catId)));
            o.set("prioridad", prioridades.getOrDefault(priId, desconocido(priId)));
            enriquecidas.add(o);
            porEstado.merge(s.path("estado").asText(), 1, Integer::sum);
        }

        ObjectNode resumen = mapper.createObjectNode();
        resumen.put("total", enriquecidas.size());
        resumen.set("porEstado", mapper.valueToTree(porEstado));

        ObjectNode respuesta = mapper.createObjectNode();
        respuesta.put("version", "v2");
        respuesta.set("resumen", resumen);
        respuesta.set("solicitudes", enriquecidas);
        return respuesta;
    }

    private static Map<Long, JsonNode> indexar(JsonNode arreglo) {
        Map<Long, JsonNode> m = new HashMap<>();
        for (JsonNode n : arreglo) m.put(n.path("id").asLong(), n);
        return m;
    }

    private ObjectNode desconocido(Long id) {
        ObjectNode n = mapper.createObjectNode();
        n.put("id", id);
        n.put("nombre", "(eliminada)");
        return n;
    }
}
