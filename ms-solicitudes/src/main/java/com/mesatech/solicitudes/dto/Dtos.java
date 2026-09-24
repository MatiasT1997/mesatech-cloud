package com.mesatech.solicitudes.dto;

import com.mesatech.solicitudes.model.EstadoSolicitud;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class Dtos {
    private Dtos() {}

    public record CrearSolicitud(
            @NotBlank @Size(max = 120) String titulo,
            @NotBlank @Size(max = 2000) String descripcion,
            @NotNull Long categoriaId,
            @NotNull Long prioridadId) {}

    public record CambioEstado(
            @NotNull EstadoSolicitud estado,
            @Size(max = 1000) String comentario) {}

    /** Identidad del usuario, propagada por el BFF desde los claims del JWT ya validado. */
    public record Usuario(String id, String nombre, String email) {}
}
