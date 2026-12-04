package com.mesatech.catalogo.controller;

import com.mesatech.catalogo.kafka.PrioridadEventoProducer;
import com.mesatech.catalogo.model.Categoria;
import com.mesatech.catalogo.model.Prioridad;
import com.mesatech.catalogo.publisher.CategoriaPublisher;
import com.mesatech.catalogo.repository.CategoriaRepository;
import com.mesatech.catalogo.repository.PrioridadRepository;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * API interna del microservicio de catalogo. Solo la consume el BFF,
 * que es quien valida el JWT y decide si el usuario puede administrar.
 */
@RestController
@RequestMapping("/internal/catalogo")
public class CatalogoController {

    private static final Logger log = LoggerFactory.getLogger(CatalogoController.class);

    private final CategoriaRepository categorias;
    private final PrioridadRepository prioridades;
    private final CategoriaPublisher publicador;
    private final PrioridadEventoProducer eventosPrioridad;

    public CatalogoController(CategoriaRepository categorias, PrioridadRepository prioridades,
                              CategoriaPublisher publicador,
                              PrioridadEventoProducer eventosPrioridad) {
        this.categorias = categorias;
        this.prioridades = prioridades;
        this.publicador = publicador;
        this.eventosPrioridad = eventosPrioridad;
    }

    @GetMapping
    public Map<String, Object> catalogo() {
        return Map.of(
                "categorias", categorias.findAll(Sort.by("nombre")),
                "prioridades", prioridades.findAll(Sort.by("nivel")));
    }

    // ---------- Categorias (flujo RabbitMQ de la EP2, intacto) ----------

    @GetMapping("/categorias/{id}")
    public Categoria categoria(@PathVariable Long id) {
        return categorias.findById(id).orElseThrow(() -> noEncontrado("Categoria", id));
    }

    /**
     * EP2: persistir en RDS Catalogo y PUBLICAR el evento son dos operaciones
     * distintas. La transaccion de base de datos no cubre al broker.
     */
    @PostMapping("/categorias")
    public ResponseEntity<Categoria> crearCategoria(@Valid @RequestBody Categoria body) {
        if (categorias.existsByNombreIgnoreCase(body.getNombre())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una categoria con ese nombre");
        }
        body.setId(null);
        Categoria guardada = categorias.save(body);

        String eventId;
        try {
            eventId = publicador.publicarCategoriaCreada(guardada);
        } catch (AmqpException e) {
            log.error("Categoria {} guardada en RDS pero sin confirmacion del broker",
                    guardada.getId(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "La categoria " + guardada.getId() + " quedo guardada en RDS Catalogo, pero no se "
                    + "pudo confirmar su publicacion en RabbitMQ. La copia local del servicio de "
                    + "Solicitudes puede no existir todavia.", e);
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .header("X-Event-Id", eventId)
                .body(guardada);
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

    // ---------- Prioridades (flujo Kafka de la EP3) ----------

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

    /**
     * EP3: el cambio de nombre de una prioridad es la operacion de negocio que
     * ORIGINA el evento prioridad.renombrada. Se publica despues de guardar, no
     * dentro de la escritura: si el broker no confirma, el cambio ya quedo
     * persistido y se informa con un 502 explicito, igual que con las
     * categorias en la EP2.
     *
     * Solo se publica cuando el nombre efectivamente cambio. Si cambia unicamente
     * el nivel o el SLA, no hay renombre que reportar.
     */
    @PutMapping("/prioridades/{id}")
    public ResponseEntity<Prioridad> actualizarPrioridad(
            @PathVariable Long id,
            @Valid @RequestBody Prioridad body,
            @RequestHeader(value = "X-Usuario-Id", required = false) String usuarioId) {

        Prioridad actual = prioridad(id);
        String nombreAnterior = actual.getNombre();

        actual.setNombre(body.getNombre());
        actual.setNivel(body.getNivel());
        actual.setSlaHoras(body.getSlaHoras());
        Prioridad guardada = prioridades.save(actual);

        boolean huboRenombre = !nombreAnterior.equals(guardada.getNombre());
        if (!huboRenombre) {
            return ResponseEntity.ok(guardada);
        }

        String eventId;
        try {
            eventId = eventosPrioridad.publicarRenombre(guardada, nombreAnterior, usuarioId);
        } catch (RuntimeException e) {
            log.error("Prioridad {} renombrada en RDS pero sin confirmacion de Kafka", id, e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "La prioridad " + id + " quedo renombrada en RDS Catalogo, pero su evento no "
                    + "pudo confirmarse en Kafka. El seguimiento del cambio puede no existir todavia.", e);
        }

        return ResponseEntity.ok()
                .header("X-Event-Id", eventId)
                .body(guardada);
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
