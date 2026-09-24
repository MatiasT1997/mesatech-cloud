package com.mesatech.solicitudes.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Flujo: CREADA -> ASIGNADA -> EN_PROCESO -> RESUELTA -> CERRADA
 * CANCELADA se permite desde cualquier estado no final.
 * Regla de negocio: solo se puede pasar a RESUELTA desde EN_PROCESO.
 */
public enum EstadoSolicitud {
    CREADA,
    ASIGNADA,
    EN_PROCESO,
    RESUELTA,
    CERRADA,
    CANCELADA;

    public Set<EstadoSolicitud> siguientesPermitidos() {
        return switch (this) {
            case CREADA -> EnumSet.of(ASIGNADA, CANCELADA);
            case ASIGNADA -> EnumSet.of(EN_PROCESO, CANCELADA);
            case EN_PROCESO -> EnumSet.of(RESUELTA, CANCELADA);
            case RESUELTA -> EnumSet.of(CERRADA, EN_PROCESO); // EN_PROCESO = reapertura
            case CERRADA, CANCELADA -> EnumSet.noneOf(EstadoSolicitud.class);
        };
    }

    public boolean puedePasarA(EstadoSolicitud destino) {
        return siguientesPermitidos().contains(destino);
    }
}
