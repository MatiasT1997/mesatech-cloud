package com.mesatech.bff.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.mesatech.bff.client.SolicitudesClient;
import com.mesatech.bff.security.Permisos;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EP2: GET /v1/categorias-disponibles
 *
 * Devuelve la COPIA LOCAL de categorias que vive en RDS Solicitudes y que llego
 * por la cola. Es lo que el frontend usa para saber que categorias ya se pueden
 * usar al registrar una solicitud.
 *
 * Queda protegido por el mismo flujo de la EP1: el JWT Authorizer de API Gateway
 * valida el token y aqui se exige ademas el scope y un rol valido.
 *
 * Importante para la defensa: este endpoint NO lee el RDS de Catalogo. La unica
 * via por la que esos datos llegaron a Solicitudes fue el evento de RabbitMQ.
 */
@RestController
@RequestMapping("/v1/categorias-disponibles")
public class CategoriasDisponiblesController {

    private final SolicitudesClient solicitudes;

    public CategoriasDisponiblesController(SolicitudesClient solicitudes) {
        this.solicitudes = solicitudes;
    }

    @GetMapping
    @PreAuthorize(Permisos.SOLICITUDES_PROPIAS)
    public JsonNode disponibles() {
        return solicitudes.categoriasDisponibles();
    }
}
