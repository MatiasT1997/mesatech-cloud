package com.mesatech.solicitudes.dto.eventos;

import jakarta.validation.constraints.*;
import java.time.Instant;

/**
 * Contrato del evento publicado en mesatech.solicitudes.creadas.
 *
 * La key del mensaje es solicitudId: todos los eventos de la misma solicitud
 * caen en la misma particion y conservan su orden.
 *
 * prioridadNivel viaja DENTRO del evento porque la regla se aplica en el
 * consumidor, y este no puede consultar el RDS de Catalogo. Es la misma
 * frontera entre dominios que se defendio en la EP2.
 */
public record SolicitudCreadaEvento(

        @NotBlank(message = "el identificador del evento es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                 message = "debe ser un UUID")
        String eventId,

        @NotBlank
        @Pattern(regexp = "^solicitud\\.creada$", message = "tipo de evento no corresponde al topico")
        String tipoEvento,

        @NotNull(message = "el momento de la operacion es obligatorio")
        @PastOrPresent(message = "no puede estar en el futuro")
        Instant ocurridoEn,

        @NotBlank @Size(max = 40)
        String origen,

        @NotNull(message = "la solicitud afectada es obligatoria")
        @Positive(message = "debe ser un identificador positivo")
        Long solicitudId,

        @NotBlank @Size(max = 120)
        String titulo,

        @NotNull @Positive
        Long categoriaId,

        @NotNull @Positive
        Long prioridadId,

        @NotBlank @Size(max = 40)
        String prioridadNombre,

        /** 1 = mas urgente. Fuera del rango 1..10 el evento no respeta el contrato. */
        @NotNull(message = "el nivel de prioridad es obligatorio")
        @Min(value = 1, message = "el nivel minimo es 1")
        @Max(value = 10, message = "el nivel maximo es 10")
        Integer prioridadNivel,

        @NotBlank @Size(max = 64)
        String solicitanteId) {

    public static final String TIPO = "solicitud.creada";
}
