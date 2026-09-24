package com.mesatech.catalogo.controller;

import com.mesatech.catalogo.model.Categoria;
import com.mesatech.catalogo.model.Prioridad;
import com.mesatech.catalogo.repository.CategoriaRepository;
import com.mesatech.catalogo.repository.PrioridadRepository;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * API interna del microservicio de catalogo. Solo la consume el BFF,
 * que es quien valida el JWT y decide si el usuario puede administrar.
 */
@RestController
@RequestMapping("/internal/catalogo")
public class CatalogoController {

    private final CategoriaRepository categorias;
    private final PrioridadRepository prioridades;

    public CatalogoController(CategoriaRepository categorias, PrioridadRepository prioridades) {
        this.categorias = categorias;
        this.prioridades = prioridades;
    }

    @GetMapping
    public Map<String, Object> catalogo() {
        return Map.of(
                "categorias", categorias.findAll(Sort.by("nombre")),
                "prioridades", prioridades.findAll(Sort.by("nivel")));
    }

    // ---------- Categorias ----------

    @GetMapping("/categorias/{id}")
    public Categoria categoria(@PathVariable Long id) {
        return categorias.findById(id).orElseThrow(() -> noEncontrado("Categoria", id));
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    public Categoria crearCategoria(@Valid @RequestBody Categoria body) {
        if (categorias.existsByNombreIgnoreCase(body.getNombre())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una categoria con ese nombre");
        }
        body.setId(null);
        return categorias.save(body);
    }

    @PutMapping("/categorias/{id}")
    public Categoria actualizarCategoria(@PathVariable Long id, @Valid @RequestBody Categoria body) {
        Categoria actual = categoria(id);
        actual.setNombre(body.getNombre());
        actual.setDescripcion(body.getDescripcion());
        actual.setActiva(body.isActiva());
        return categorias.save(actual);
    }

    @DeleteMapping("/categorias/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarCategoria(@PathVariable Long id) {
        categorias.delete(categoria(id));
    }

    // ---------- Prioridades ----------

    @GetMapping("/prioridades/{id}")
    public Prioridad prioridad(@PathVariable Long id) {
        return prioridades.findById(id).orElseThrow(() -> noEncontrado("Prioridad", id));
    }

    @PostMapping("/prioridades")
    @ResponseStatus(HttpStatus.CREATED)
    public Prioridad crearPrioridad(@Valid @RequestBody Prioridad body) {
        if (prioridades.existsByNombreIgnoreCase(body.getNombre())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una prioridad con ese nombre");
        }
        body.setId(null);
        return prioridades.save(body);
    }

    @PutMapping("/prioridades/{id}")
    public Prioridad actualizarPrioridad(@PathVariable Long id, @Valid @RequestBody Prioridad body) {
        Prioridad actual = prioridad(id);
        actual.setNombre(body.getNombre());
        actual.setNivel(body.getNivel());
        actual.setSlaHoras(body.getSlaHoras());
        return prioridades.save(actual);
    }

    @DeleteMapping("/prioridades/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarPrioridad(@PathVariable Long id) {
        prioridades.delete(prioridad(id));
    }

    private static ResponseStatusException noEncontrado(String tipo, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, tipo + " " + id + " no existe");
    }
}
