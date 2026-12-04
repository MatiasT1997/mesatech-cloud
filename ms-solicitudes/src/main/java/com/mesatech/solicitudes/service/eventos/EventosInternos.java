package com.mesatech.solicitudes.service.eventos;

import com.mesatech.solicitudes.model.Solicitud;

/**
 * Eventos internos de Spring, no de Kafka. Sirven para separar dos cosas que
 * no deben estar en la misma transaccion: la escritura en RDS y la publicacion
 * en el broker.
 */
public final class EventosInternos {
    private EventosInternos() {}

    public record SolicitudCreada(Solicitud solicitud) {}

    public record EstadoCambiado(Solicitud solicitud, String estadoAnterior,
                                 String comentario, String usuarioId) {}
}
