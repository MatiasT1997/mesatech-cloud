package com.mesatech.bff.security;

/**
 * Expresiones SpEL reutilizadas en @PreAuthorize.
 * Scopes (permisos delegados de la app "MesaTech API"):
 *   Solicitudes.Gestionar  -> crear/consultar/actualizar solicitudes
 *   Catalogo.Leer          -> consultar catalogo
 *   Catalogo.Administrar   -> mantener catalogo
 * App roles: Cliente, Operador, Administrador
 */
public final class Permisos {
    private Permisos() {}

    public static final String SOLICITUDES_PROPIAS =
            "hasAuthority('SCOPE_Solicitudes.Gestionar') and hasAnyRole('Cliente','Operador','Administrador')";

    public static final String SOLICITUDES_GESTION =
            "hasAuthority('SCOPE_Solicitudes.Gestionar') and hasAnyRole('Operador','Administrador')";

    public static final String CATALOGO_LEER =
            "hasAuthority('SCOPE_Catalogo.Leer')";

    public static final String CATALOGO_ADMIN =
            "hasAuthority('SCOPE_Catalogo.Administrar') and hasRole('Administrador')";
}
