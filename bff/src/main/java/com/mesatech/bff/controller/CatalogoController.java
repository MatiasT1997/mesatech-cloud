package com.mesatech.bff.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.mesatech.bff.client.CatalogoClient;
import com.mesatech.bff.security.Permisos;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

/**
 * GET  /v1/catalogo                       -> cualquier usuario con scope Catalogo.Leer
 * POST/PUT/DELETE /v1/catalogo/{tipo}/..  -> solo Administrador con scope Catalogo.Administrar
 * tipo = categorias | prioridades
 */
@RestController
@RequestMapping("/v1/catalogo")
public class CatalogoController {

    private static final Set<String> TIPOS = Set.of("categorias", "prioridades");

    private final CatalogoClient catalogo;

    public CatalogoController(CatalogoClient catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping
    @PreAuthorize(Permisos.CATALOGO_LEER)
    public JsonNode obtener() {
        return catalogo.catalogo();
    }

    @PostMapping("/{tipo}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Permisos.CATALOGO_ADMIN)
    public JsonNode crear(@PathVariable String tipo, @RequestBody JsonNode body) {
        return catalogo.crear(validar(tipo), body);
    }

    @PutMapping("/{tipo}/{id}")
    @PreAuthorize(Permisos.CATALOGO_ADMIN)
    public JsonNode actualizar(@PathVariable String tipo, @PathVariable Long id, @RequestBody JsonNode body) {
        return catalogo.actualizar(validar(tipo), id, body);
    }

    @DeleteMapping("/{tipo}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(Permisos.CATALOGO_ADMIN)
    public void eliminar(@PathVariable String tipo, @PathVariable Long id) {
        catalogo.eliminar(validar(tipo), id);
    }

    private static String validar(String tipo) {
        if (!TIPOS.contains(tipo)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tipo de catalogo no valido: " + tipo);
        }
        return tipo;
    }
}
