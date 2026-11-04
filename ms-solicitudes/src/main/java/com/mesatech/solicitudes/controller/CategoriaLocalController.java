package com.mesatech.solicitudes.controller;

import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.service.CategoriaLocalService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * EP2: expone la copia local de categorias que llego por mensajeria.
 *
 * Es el endpoint que usa el frontend para saber que categorias ya estan
 * disponibles para registrar una solicitud. Queda protegido por el mismo flujo
 * de la EP1: React -> API Gateway (JWT Authorizer) -> BFF (@PreAuthorize) ->
 * este servicio interno.
 */
@RestController
@RequestMapping("/internal/categorias")
public class CategoriaLocalController {

    private final CategoriaLocalService categorias;

    public CategoriaLocalController(CategoriaLocalService categorias) {
        this.categorias = categorias;
    }

    @GetMapping
    public List<CategoriaLocal> disponibles() {
        return categorias.listar();
    }
}
