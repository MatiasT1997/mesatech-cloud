package com.mesatech.bff.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Traduce errores a JSON. Las AccessDeniedException NO se capturan aqui:
 * las maneja Spring Security (403).
 */
@RestControllerAdvice
public class ErrorHandler {

    private final ObjectMapper mapper;

    public ErrorHandler(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /** Propaga el error de negocio del microservicio (ej. 409 regla de estado). */
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<Object> microservicio(RestClientResponseException ex) {
        try {
            JsonNode body = mapper.readTree(ex.getResponseBodyAsString());
            return ResponseEntity.status(ex.getStatusCode()).body(body);
        } catch (Exception e) {
            return body(HttpStatus.valueOf(ex.getStatusCode().value()), "Error en microservicio");
        }
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Object> noDisponible(ResourceAccessException ex) {
        return body(HttpStatus.SERVICE_UNAVAILABLE, "Microservicio no disponible");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Object> status(ResponseStatusException ex) {
        return body(HttpStatus.valueOf(ex.getStatusCode().value()), ex.getReason());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Object> validacion(MethodArgumentNotValidException ex) {
        String detalle = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return body(HttpStatus.BAD_REQUEST, detalle);
    }

    private static ResponseEntity<Object> body(HttpStatus status, String mensaje) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("timestamp", Instant.now().toString());
        m.put("status", status.value());
        m.put("error", status.getReasonPhrase());
        m.put("mensaje", mensaje);
        return ResponseEntity.status(status).body(m);
    }
}
