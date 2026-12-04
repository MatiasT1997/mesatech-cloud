package com.mesatech.solicitudes.dto.eventos;

import jakarta.validation.constraints.*;
import java.time.Instant;

/**
 * Contrato del evento publicado en mesatech.solicitudes.estado.
 *
 * Los estados viajan como TEXTO con @Pattern y no como enum. Si fueran enum,
 * un valor fuera del dominio reventaria en Jackson durante la deserializacion
 * y el rechazo no podria explicarse por campo. Como texto validado, el fallo
 * ocurre en @Valid y se puede informar el campo y el motivo.
 */
public record SolicitudEstadoEvento(

        @NotBlank
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                 message = "debe ser un UUID")
        String eventId,

        @NotBlank
        @Pattern(regexp = "^solicitud\\.estado-cambiado$", message = "tipo de evento no corresponde al topico")
        String tipoEvento,

        @NotNull @PastOrPresent
        Instant ocurridoEn,

        @NotBlank @Size(max = 40)
        String origen,

        @NotNull @Positive
        Long solicitudId,

        /** Nulo solo en la creacion; en un cambio de estado siempre viene. */
        @Pattern(regexp = DOMINIO, message = "estado anterior fuera del dominio")
        String estadoAnterior,

        @NotBlank(message = "el estado nuevo es obligatorio")
        @Pattern(regexp = DOMINIO, message = "estado nuevo fuera del dominio")
        String estadoNuevo,

        @Size(max = 1000)
        String comentario,

        @NotBlank @Size(max = 64)
        String usuarioId) {

    public static final String TIPO = "solicitud.estado-cambiado";

    public static final String DOMINIO =
            "^(CREADA|ASIGNADA|EN_PROCESO|RESUELTA|CERRADA|CANCELADA)$";
}
