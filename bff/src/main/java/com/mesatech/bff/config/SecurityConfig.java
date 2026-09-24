package com.mesatech.bff.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Segunda capa de seguridad (la primera es el JWT Authorizer de API Gateway).
 * El BFF actua como OAuth2 Resource Server y valida:
 *  - firma      : con las llaves publicas (JWKS) de Entra ID
 *  - issuer     : https://login.microsoftonline.com/{tenant}/v2.0
 *  - audience   : el Client ID de la app "MesaTech API"
 *  - exp / nbf  : vigencia del token (60 s de tolerancia)
 * Luego convierte "scp" en SCOPE_* y "roles" en ROLE_* para autorizar.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final MesatechProperties props;
    private final ObjectMapper mapper;

    public SecurityConfig(MesatechProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)          // API stateless con Bearer token
            .cors(AbstractHttpConfigurer::disable)          // CORS lo resuelve API Gateway
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/v1/**", "/v2/**").authenticated()
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                .authenticationEntryPoint((req, res, ex) ->
                        escribirError(res, 401, "Token ausente, invalido o expirado: " + ex.getMessage()))
                .accessDeniedHandler((req, res, ex) ->
                        escribirError(res, 403, "No tiene permisos para esta operacion")))
            // Tambien para los rechazos de @PreAuthorize
            .exceptionHandling(e -> e.accessDeniedHandler((req, res, ex) ->
                        escribirError(res, 403, "No tiene permisos para esta operacion")));
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder() {
        MesatechProperties.Security sec = props.security();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(sec.jwkSetUri()).build();

        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> {
            List<String> aud = jwt.getAudience();
            boolean ok = aud != null && aud.stream().anyMatch(sec.audiences()::contains);
            return ok ? OAuth2TokenValidatorResult.success()
                      : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                            "Audience no valida: " + aud, null));
        };

        // createDefaultWithIssuer = JwtTimestampValidator (exp/nbf) + JwtIssuerValidator
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(sec.issuer()),
                audienceValidator));
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setPrincipalClaimName("oid");
        converter.setJwtGrantedAuthoritiesConverter(this::extraerAutoridades);
        return converter;
    }

    private Collection<GrantedAuthority> extraerAutoridades(Jwt jwt) {
        List<GrantedAuthority> autoridades = new ArrayList<>();

        // Scopes delegados: claim "scp" separado por espacios
        String scp = jwt.getClaimAsString("scp");
        if (scp != null) {
            for (String s : scp.split(" ")) {
                if (!s.isBlank()) autoridades.add(new SimpleGrantedAuthority("SCOPE_" + s));
            }
        }

        // App roles asignados al usuario en Entra ID: claim "roles"
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles == null || roles.isEmpty()) {
            roles = List.of(props.security().rolPorDefecto());
        }
        roles.forEach(r -> autoridades.add(new SimpleGrantedAuthority("ROLE_" + r)));
        return autoridades;
    }

    private void escribirError(HttpServletResponse res, int status, String mensaje) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status);
        body.put("origen", "BFF / Spring Security");
        body.put("mensaje", mensaje);
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        if (status == 401) res.setHeader("WWW-Authenticate", "Bearer");
        mapper.writeValue(res.getOutputStream(), body);
    }
}
