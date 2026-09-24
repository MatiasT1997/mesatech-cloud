package com.mesatech.bff.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.mesatech.bff.client.CatalogoClient;
import com.mesatech.bff.client.SolicitudesClient;
import com.mesatech.bff.config.MesatechProperties;
import com.mesatech.bff.security.Permisos;
import com.mesatech.bff.security.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * API v1 de solicitudes. Contrato original: devuelve los IDs de categoria y prioridad.
 */
@RestController
@RequestMapping("/v1/solicitudes")
public class SolicitudesV1Controller {

    public record CrearSolicitudRequest(
            @NotBlank @Size(max = 120) String titulo,
            @NotBlank @Size(max = 2000) String descripcion,
            @NotNull Long categoriaId,
            @NotNull Long prioridadId) {}

    public record CambioEstadoRequest(@NotBlank String estado, @Size(max = 1000) String comentario) {}

    private final SolicitudesClient solicitudes;
    private final CatalogoClient catalogo;
    private final String rolPorDefecto;

    public SolicitudesV1Controller(SolicitudesClient solicitudes, CatalogoClient catalogo,
                                   MesatechProperties props) {
        this.solicitudes = solicitudes;
        this.catalogo = catalogo;
        this.rolPorDefecto = props.security().rolPorDefecto();
    }

    /** POST /v1/solicitudes - crear (Cliente, Operador, Administrador). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Permisos.SOLICITUDES_PROPIAS)
    public JsonNode crear(@Valid @RequestBody CrearSolicitudRequest req, @AuthenticationPrincipal Jwt jwt) {
        // Orquestacion: el BFF verifica contra ms-catalogo antes de crear en ms-solicitudes
        if (!catalogo.existe("categorias", req.categoriaId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoria no existe");
        }
        if (!catalogo.existe("prioridades", req.prioridadId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La prioridad no existe");
        }
        return solicitudes.crear(req, usuario(jwt));
    }

    /** GET /v1/solicitudes/mias - solicitudes del usuario autenticado (claim oid). */
    @GetMapping("/mias")
    @PreAuthorize(Permisos.SOLICITUDES_PROPIAS)
    public JsonNode mias(@AuthenticationPrincipal Jwt jwt) {
        return solicitudes.delUsuario(usuario(jwt).id());
    }

    /** GET /v1/solicitudes - todas (Operador, Administrador). Filtros opcionales. */
    @GetMapping
    @PreAuthorize(Permisos.SOLICITUDES_GESTION)
    public JsonNode todas(@RequestParam(required = false) String estado,
                          @RequestParam(defaultValue = "false") boolean asignadasAMi,
                          @AuthenticationPrincipal Jwt jwt) {
        return solicitudes.listar(estado, asignadasAMi ? usuario(jwt).id() : null);
    }

    /** GET /v1/solicitudes/{id} - el duenio o un gestor. */
    @GetMapping("/{id}")
    @PreAuthorize(Permisos.SOLICITUDES_PROPIAS)
    public JsonNode obtener(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        JsonNode s = solicitudes.obtener(id);
        verificarAcceso(s, usuario(jwt));
        return s;
    }

    /** GET /v1/solicitudes/{id}/historial - trazabilidad de la atencion. */
    @GetMapping("/{id}/historial")
    @PreAuthorize(Permisos.SOLICITUDES_PROPIAS)
    public JsonNode historial(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        verificarAcceso(solicitudes.obtener(id), usuario(jwt));
        return solicitudes.historial(id);
    }

    /** PATCH /v1/solicitudes/{id}/estado - cambio de estado (Operador, Administrador). */
    @PatchMapping("/{id}/estado")
    @PreAuthorize(Permisos.SOLICITUDES_GESTION)
    public JsonNode cambiarEstado(@PathVariable Long id, @Valid @RequestBody CambioEstadoRequest req,
                                  @AuthenticationPrincipal Jwt jwt) {
        return solicitudes.cambiarEstado(id, req, usuario(jwt));
    }

    private UsuarioActual usuario(Jwt jwt) {
        return UsuarioActual.desde(jwt, rolPorDefecto);
    }

    /** Un Cliente solo puede ver sus propias solicitudes. */
    private static void verificarAcceso(JsonNode solicitud, UsuarioActual u) {
        String duenio = solicitud.path("solicitanteId").asText();
        if (!u.esGestor() && !duenio.equals(u.id())) {
            throw new AccessDeniedException("La solicitud pertenece a otro usuario");
        }
    }
}
