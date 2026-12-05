package com.mesatech.solicitudes.controller;

import com.mesatech.solicitudes.dto.Dtos.CrearSolicitud;
import com.mesatech.solicitudes.dto.Dtos.Usuario;
import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import com.mesatech.solicitudes.repository.SeguimientoRepository;
import com.mesatech.solicitudes.service.SolicitudService;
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

/**
 * Utilidades de operacion, para reproducir el incidente de consumer lag y para
 * que un operador reconstruya un caso a partir de un eventId.
 *
 * Esta API es interna: escucha donde escucha el microservicio y el security
 * group solo acepta al BFF. No se expone por API Gateway.
 */
@RestController
@RequestMapping("/internal/operacion")
public class OperacionController {

    private final KafkaListenerEndpointRegistry registro;
    private final SolicitudService solicitudes;
    private final SeguimientoRepository seguimiento;

    public OperacionController(KafkaListenerEndpointRegistry registro,
                               SolicitudService solicitudes,
                               SeguimientoRepository seguimiento) {
        this.registro = registro;
        this.solicitudes = solicitudes;
        this.seguimiento = seguimiento;
    }

    // ---------------------------------------------------- consumo: pausa y reanudacion

    /**
     * Detiene el consumo sin detener la aplicacion. Los productores siguen
     * publicando y el lag crece: es el incidente que pide la evaluacion.
     */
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
        m.put("concurrencia", c.getAssignedPartitions() == null ? null : c.getAssignedPartitions().size());
        return m;
    }

    // ---------------------------------------------------- lote para la prueba de carga

    /**
     * Ejecuta N veces la operacion de negocio real de creacion. No publica
     * eventos sinteticos: cada solicitud se persiste y su evento lo origina
     * el mismo flujo que usa la interfaz.
     */
    @PostMapping("/lote")
    public Map<String, Object> lote(@RequestParam(defaultValue = "50") int n,
                                    @RequestParam Long categoriaId,
                                    @RequestParam(defaultValue = "3") Long prioridadId) {
        if (n < 1 || n > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "n debe estar entre 1 y 1000");
        }
        long inicio = System.currentTimeMillis();
        int ok = 0;
        for (int i = 1; i <= n; i++) {
            try {
                solicitudes.crear(new CrearSolicitud(
                                "Carga " + i + " de " + n,
                                "Solicitud generada para la prueba de lectura concurrente",
                                categoriaId, prioridadId),
                        new Usuario("lote-operacion", "Prueba de carga", "lote@mesatech.local"));
                ok++;
            } catch (RuntimeException e) {
                // se registra el fallo pero el lote continua
            }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("solicitadas", n);
        r.put("creadas", ok);
        r.put("milisegundos", System.currentTimeMillis() - inicio);
        return r;
    }

    // ---------------------------------------------------- reconstruccion de un caso

    /** Dado un eventId del log, devuelve su efecto en RDS. */
    @GetMapping("/eventos/{eventId}")
    public SeguimientoSolicitud porEvento(@PathVariable String eventId) {
        return seguimiento.findByEventId(eventId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "El evento " + eventId + " no produjo ninguna escritura de negocio. "
                        + "Si fue rechazado por validacion, su motivo esta en operacion.jsonl "
                        + "y el mensaje en el topico mesatech.eventos.rechazados."));
    }

    /**
     * Ultimos resultados de regla escritos en el RDS, del mas reciente al mas
     * antiguo. Es la vista que consume el frontend para mostrar, por cada
     * evento, en que particion y con que offset llego y que decidio la regla.
     */
    @GetMapping("/seguimiento")
    public List<SeguimientoSolicitud> recientes(@RequestParam(defaultValue = "20") int limite) {
        int n = Math.min(Math.max(limite, 1), 100);
        return seguimiento.findAll(
                PageRequest.of(0, n, Sort.by(Sort.Direction.DESC, "procesadoEn"))).getContent();
    }

    @GetMapping("/seguimiento/{solicitudId}")
    public List<SeguimientoSolicitud> porSolicitud(@PathVariable Long solicitudId) {
        return seguimiento.findBySolicitudId(solicitudId, Sort.by("procesadoEn"));
    }
}
