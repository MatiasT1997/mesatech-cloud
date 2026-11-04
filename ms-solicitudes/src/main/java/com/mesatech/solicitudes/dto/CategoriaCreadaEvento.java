package com.mesatech.solicitudes.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Lado consumidor del contrato del evento publicado por Catalogo.
 *
 * Se ignoran los campos desconocidos a proposito: si el publicador agrega
 * informacion nueva al evento, este servicio no se cae.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CategoriaCreadaEvento(
        String eventId,
        String tipoEvento,
        Instant fechaEvento,
        Long categoriaId,
        String nombre,
        String descripcion,
        Boolean activa) {
}
