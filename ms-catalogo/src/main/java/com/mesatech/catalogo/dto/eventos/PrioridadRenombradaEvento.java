package com.mesatech.catalogo.dto.eventos;

import jakarta.validation.constraints.*;
import java.time.Instant;

/**
 * Contrato del evento publicado en mesatech.catalogo.prioridad.
 *
 * La key del mensaje es prioridadId: los cambios sucesivos de la misma
 * prioridad caen en la misma particion y conservan su orden, que es lo que
 * permite reconstruir la secuencia de renombres.
 */
public record PrioridadRenombradaEvento(

        @NotBlank
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                 message = "debe ser un UUID")
        String eventId,

        @NotBlank
        @Pattern(regexp = "^prioridad\\.renombrada$", message = "tipo de evento no corresponde al topico")
        String tipoEvento,

        @NotNull @PastOrPresent
        Instant ocurridoEn,

        @NotBlank @Size(max = 40)
        String origen,

        @NotNull @Positive
        Long prioridadId,

        @NotBlank(message = "el nombre anterior es obligatorio")
        @Size(max = 40, message = "el nombre no puede exceder 40 caracteres")
        String nombreAnterior,

        @NotBlank(message = "el nombre nuevo es obligatorio y no puede estar en blanco")
        @Size(max = 40, message = "el nombre no puede exceder 40 caracteres")
        String nombreNuevo,

        @NotNull @Min(1) @Max(10)
        Integer nivel,

        @NotBlank @Size(max = 64)
        String usuarioId) {

    public static final String TIPO = "prioridad.renombrada";
}
