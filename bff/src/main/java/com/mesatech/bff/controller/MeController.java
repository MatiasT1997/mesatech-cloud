package com.mesatech.bff.controller;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET /v1/me - muestra lo que el BFF "ve" del token despues de validarlo.
 * Util para la evidencia de JWT y claims.
 */
@RestController
public class MeController {

    @GetMapping("/v1/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt, JwtAuthenticationToken auth) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("oid", jwt.getClaimAsString("oid"));
        m.put("name", jwt.getClaimAsString("name"));
        m.put("preferred_username", jwt.getClaimAsString("preferred_username"));
        m.put("iss", jwt.getIssuer() == null ? null : jwt.getIssuer().toString());
        m.put("aud", jwt.getAudience());
        m.put("scp", jwt.getClaimAsString("scp"));
        m.put("roles", jwt.getClaimAsStringList("roles"));
        m.put("iat", jwt.getIssuedAt());
        m.put("exp", jwt.getExpiresAt());
        m.put("authoritiesSpring", auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
        return m;
    }
}
