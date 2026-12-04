package com.mesatech.catalogo.kafka;

/** Nombres de los topicos de este dominio. */
public final class Topicos {
    private Topicos() {}

    public static final String PRIORIDAD  = "mesatech.catalogo.prioridad";
    public static final String RECHAZADOS = "mesatech.eventos.rechazados";

    public static final String GRUPO_PRIORIDAD = "ms-catalogo-prioridad";
}
