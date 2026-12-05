package com.mesatech.bff.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.mesatech.bff.security.UsuarioActual;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Cliente HTTP hacia ms-solicitudes. El BFF nunca toca la base de datos. */
@Component
public class SolicitudesClient {

    private final RestClient http;

    public SolicitudesClient(@Qualifier("solicitudesRestClient") RestClient http) {
        this.http = http;
    }

    public JsonNode crear(Object body, UsuarioActual u) {
        return http.post().uri("/internal/solicitudes")
                .header("X-User-Id", u.id())
                .header("X-User-Name", enc(u.nombre()))
                .header("X-User-Email", enc(u.email()))
                .body(body)
                .retrieve().body(JsonNode.class);
    }

    public JsonNode delUsuario(String usuarioId) {
        return http.get().uri("/internal/solicitudes/usuario/{id}", usuarioId)
                .retrieve().body(JsonNode.class);
    }

    public JsonNode listar(String estado, String operadorId) {
        return http.get().uri(b -> {
                    b.path("/internal/solicitudes");
                    if (estado != null) b.queryParam("estado", estado);
                    if (operadorId != null) b.queryParam("operadorId", operadorId);
                    return b.build();
                })
                .retrieve().body(JsonNode.class);
    }

    public JsonNode obtener(Long id) {
        return http.get().uri("/internal/solicitudes/{id}", id).retrieve().body(JsonNode.class);
    }

    public JsonNode historial(Long id) {
        return http.get().uri("/internal/solicitudes/{id}/historial", id).retrieve().body(JsonNode.class);
    }

    public JsonNode cambiarEstado(Long id, Object body, UsuarioActual u) {
        return http.patch().uri("/internal/solicitudes/{id}/estado", id)
                .header("X-User-Id", u.id())
                .header("X-User-Name", enc(u.nombre()))
                .body(body)
                .retrieve().body(JsonNode.class);
    }

    /**
     * EP2: copia local de categorias que el microservicio de Solicitudes recibio
     * por mensajeria. No consulta el RDS de Catalogo.
     */
    public JsonNode categoriasDisponibles() {
        return http.get().uri("/internal/categorias").retrieve().body(JsonNode.class);
    }

    /** EP3: ultimos resultados de regla escritos en RDS Solicitudes. */
    public JsonNode seguimientoReciente(int limite) {
        return http.get().uri(b -> b.path("/internal/operacion/seguimiento")
                        .queryParam("limite", limite).build())
                .retrieve().body(JsonNode.class);
    }

    /** EP3: estado de los listeners de Kafka (corriendo o pausados). */
    public JsonNode consumo() {
        return http.get().uri("/internal/operacion/consumo").retrieve().body(JsonNode.class);
    }

    private static String enc(String v) {
        return v == null ? "" : URLEncoder.encode(v, StandardCharsets.UTF_8);
    }
}
