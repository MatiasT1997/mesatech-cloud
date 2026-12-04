package com.mesatech.solicitudes.kafka;

/** Nombres de los topicos. Centralizados para que un cambio no se disperse. */
public final class Topicos {
    private Topicos() {}

    public static final String CREADAS    = "mesatech.solicitudes.creadas";
    public static final String ESTADO     = "mesatech.solicitudes.estado";
    public static final String RECHAZADOS = "mesatech.eventos.rechazados";

    public static final String GRUPO_CREADAS = "ms-solicitudes-creadas";
    public static final String GRUPO_ESTADO  = "ms-solicitudes-estado";
}
