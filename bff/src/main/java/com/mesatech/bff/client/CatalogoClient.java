package com.mesatech.bff.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Cliente HTTP hacia ms-catalogo. */
@Component
public class CatalogoClient {

    private final RestClient http;

    public CatalogoClient(@Qualifier("catalogoRestClient") RestClient http) {
        this.http = http;
    }

    public JsonNode catalogo() {
        return http.get().uri("/internal/catalogo").retrieve().body(JsonNode.class);
    }

    /** tipo = "categorias" | "prioridades" */
    public boolean existe(String tipo, Long id) {
        try {
            http.get().uri("/internal/catalogo/{tipo}/{id}", tipo, id).retrieve().toBodilessEntity();
            return true;
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 404) return false;
            throw e;
        }
    }

    public JsonNode crear(String tipo, JsonNode body) {
        return http.post().uri("/internal/catalogo/{tipo}", tipo)
                .body(body).retrieve().body(JsonNode.class);
    }

    public JsonNode actualizar(String tipo, Long id, JsonNode body) {
        return http.put().uri("/internal/catalogo/{tipo}/{id}", tipo, id)
                .body(body).retrieve().body(JsonNode.class);
    }

    /** EP3: ultimos resultados de la regla de renombre en RDS Catalogo. */
    public JsonNode seguimientoReciente(int limite) {
        return http.get().uri(b -> b.path("/internal/operacion/seguimiento")
                        .queryParam("limite", limite).build())
                .retrieve().body(JsonNode.class);
    }

    /** EP3: estado de los listeners de Kafka. */
    public JsonNode consumo() {
        return http.get().uri("/internal/operacion/consumo").retrieve().body(JsonNode.class);
    }

    public void eliminar(String tipo, Long id) {
        http.delete().uri("/internal/catalogo/{tipo}/{id}", tipo, id).retrieve().toBodilessEntity();
    }
}
