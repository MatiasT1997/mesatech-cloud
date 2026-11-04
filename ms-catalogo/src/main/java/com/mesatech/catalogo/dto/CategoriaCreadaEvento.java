package com.mesatech.catalogo.dto;

import java.time.Instant;

/**
 * Contrato del evento publicado por el microservicio de Catalogo (EP2).
 *
 * Campos minimos exigidos por la evaluacion:
 *   eventId      identificador unico de ESTE evento (UUID v4)
 *   tipoEvento   nombre del hecho de negocio, en pasado: "categoria.creada"
 *   fechaEvento  instante de publicacion en ISO-8601 UTC
 *   categoriaId  id ORIGINAL de la categoria en RDS Catalogo (no se reemplaza)
 *   nombre       nombre de la categoria
 *
 * Se agregan descripcion y activa porque el consumidor necesita mostrar la
 * copia local completa al registrar una solicitud.
 *
 * Ejemplo real del mensaje:
 * {
 *   "eventId": "3f2b7c18-5a64-4a1e-8d09-9f6b2c7d1e4a",
 *   "tipoEvento": "categoria.creada",
 *   "fechaEvento": "2026-11-05T23:41:07.512Z",
 *   "categoriaId": 7,
 *   "nombre": "Telefonia IP",
 *   "descripcion": "Anexos, softphone y centrales",
 *   "activa": true
 * }
 */
public record CategoriaCreadaEvento(
        String eventId,
        String tipoEvento,
        Instant fechaEvento,
        Long categoriaId,
        String nombre,
        String descripcion,
        boolean activa) {

    public static final String TIPO_CATEGORIA_CREADA = "categoria.creada";
}
