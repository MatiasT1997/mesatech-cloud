package com.mesatech.solicitudes.controller;

import com.mesatech.solicitudes.dto.Dtos.CambioEstado;
import com.mesatech.solicitudes.dto.Dtos.CrearSolicitud;
import com.mesatech.solicitudes.dto.Dtos.Usuario;
import com.mesatech.solicitudes.model.EstadoSolicitud;
import com.mesatech.solicitudes.model.HistorialEstado;
import com.mesatech.solicitudes.model.Solicitud;
import com.mesatech.solicitudes.service.SolicitudService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * API interna. La identidad del usuario llega en headers X-User-* que agrega el BFF
 * despues de validar el JWT; este servicio no se expone a Internet (escucha en 127.0.0.1).
 */
@RestController
@RequestMapping("/internal/solicitudes")
public class SolicitudController {

    private final SolicitudService service;

    public SolicitudController(SolicitudService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Solicitud crear(@Valid @RequestBody CrearSolicitud req,
                           @RequestHeader("X-User-Id") String userId,
                           @RequestHeader(value = "X-User-Name", required = false) String nombre,
                           @RequestHeader(value = "X-User-Email", required = false) String email) {
        return service.crear(req, new Usuario(userId, decode(nombre), decode(email)));
    }

    @GetMapping("/usuario/{usuarioId}")
    public List<Solicitud> delUsuario(@PathVariable String usuarioId) {
        return service.delUsuario(usuarioId);
    }

    @GetMapping
    public List<Solicitud> listar(@RequestParam(required = false) EstadoSolicitud estado,
                                  @RequestParam(required = false) String operadorId) {
        return service.listar(estado, operadorId);
    }

    @GetMapping("/{id}")
    public Solicitud obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/{id}/historial")
    public List<HistorialEstado> historial(@PathVariable Long id) {
        return service.historial(id);
    }

    @PatchMapping("/{id}/estado")
    public Solicitud cambiarEstado(@PathVariable Long id,
                                   @Valid @RequestBody CambioEstado req,
                                   @RequestHeader("X-User-Id") String userId,
                                   @RequestHeader(value = "X-User-Name", required = false) String nombre) {
        return service.cambiarEstado(id, req, new Usuario(userId, decode(nombre), null));
    }

    /** El BFF envia nombre/email URL-encoded para soportar tildes y n en headers HTTP. */
    private static String decode(String valor) {
        return valor == null ? null : URLDecoder.decode(valor, StandardCharsets.UTF_8);
    }
}
