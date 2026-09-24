package com.mesatech.bff.security;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

/** Datos del usuario extraidos de los claims del Access Token ya validado. */
public record UsuarioActual(String id, String nombre, String email, List<String> roles) {

    public static UsuarioActual desde(Jwt jwt, String rolPorDefecto) {
        String email = primero(jwt.getClaimAsString("preferred_username"),
                jwt.getClaimAsString("email"), jwt.getClaimAsString("upn"));
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles == null || roles.isEmpty()) roles = List.of(rolPorDefecto);
        return new UsuarioActual(jwt.getClaimAsString("oid"),
                jwt.getClaimAsString("name"), email, roles);
    }

    public boolean esGestor() {
        return roles.contains("Operador") || roles.contains("Administrador");
    }

    private static String primero(String... valores) {
        for (String v : valores) if (v != null && !v.isBlank()) return v;
        return null;
    }
}
