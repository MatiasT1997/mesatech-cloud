package com.mesatech.catalogo.controller;

import com.mesatech.catalogo.model.SeguimientoPrioridad;
import com.mesatech.catalogo.repository.SeguimientoPrioridadRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Utilidades de operacion del dominio de catalogo. API interna. */
@RestController
@RequestMapping("/internal/operacion")
public class OperacionController {

    private final KafkaListenerEndpointRegistry registro;
    private final SeguimientoPrioridadRepository seguimiento;

    public OperacionController(KafkaListenerEndpointRegistry registro,
                               SeguimientoPrioridadRepository seguimiento) {
        this.registro = registro;
        this.seguimiento = seguimiento;
    }

    @PostMapping("/consumo/{listener}/pausar")
    public Map<String, Object> pausar(@PathVariable String listener) {
        contenedor(listener).pause();
        return estado(listener);
    }

    @PostMapping("/consumo/{listener}/reanudar")
    public Map<String, Object> reanudar(@PathVariable String listener) {
        contenedor(listener).resume();
        return estado(listener);
    }

    @GetMapping("/consumo")
    public List<Map<String, Object>> consumo() {
        return registro.getListenerContainerIds().stream().map(this::estado).toList();
    }

    @GetMapping("/eventos/{eventId}")
    public SeguimientoPrioridad porEvento(@PathVariable String eventId) {
        return seguimiento.findByEventId(eventId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "El evento " + eventId + " no produjo escritura de negocio. Si fue "
                        + "rechazado por validacion, el motivo esta en operacion.jsonl y el "
                        + "mensaje en mesatech.eventos.rechazados."));
    }

    /** Ultimos resultados de la regla de renombre, del mas reciente al mas antiguo. */
    @GetMapping("/seguimiento")
    public List<SeguimientoPrioridad> recientes(@RequestParam(defaultValue = "20") int limite) {
        int n = Math.min(Math.max(limite, 1), 100);
        return seguimiento.findAll(
                PageRequest.of(0, n, Sort.by(Sort.Direction.DESC, "procesadoEn"))).getContent();
    }

    @GetMapping("/seguimiento/{prioridadId}")
    public List<SeguimientoPrioridad> porPrioridad(@PathVariable Long prioridadId) {
        return seguimiento.findByPrioridadId(prioridadId, Sort.by("procesadoEn"));
    }

    private MessageListenerContainer contenedor(String id) {
        MessageListenerContainer c = registro.getListenerContainer(id);
        if (c == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No existe el listener " + id + ". Disponibles: " + registro.getListenerContainerIds());
        }
        return c;
    }

    private Map<String, Object> estado(String id) {
        MessageListenerContainer c = registro.getListenerContainer(id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("listener", id);
        m.put("corriendo", c.isRunning());
        m.put("pausado", c.isContainerPaused() || c.isPauseRequested());
        m.put("grupo", c.getGroupId());
        return m;
    }
}
