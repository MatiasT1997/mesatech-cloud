package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.dto.eventos.SolicitudCreadaEvento;
import com.mesatech.solicitudes.dto.eventos.SolicitudEstadoEvento;
import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import com.mesatech.solicitudes.repository.SeguimientoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Las dos reglas de negocio del dominio de solicitudes. Cada una tiene
 * exactamente dos resultados posibles y escribe su decision en RDS Solicitudes,
 * que es el RDS propietario de este microservicio.
 */
@Service
public class SeguimientoService {

    /** Niveles que la mesa trata de forma preferente: Critica (1) y Alta (2). */
    public static final int NIVEL_PREFERENTE_MAXIMO = 2;

    /** Estados en los que la solicitud deja de estar en atencion. */
    private static final Set<String> ESTADOS_DE_SALIDA = Set.of("RESUELTA", "CERRADA");

    public static final String ATENCION_PREFERENTE     = "ATENCION_PREFERENTE";
    public static final String ATENCION_NORMAL         = "ATENCION_NORMAL";
    public static final String SALIO_DE_ATENCION       = "SALIO_DE_ATENCION";
    public static final String CONTINUA_EN_SEGUIMIENTO = "CONTINUA_EN_SEGUIMIENTO";

    private final SeguimientoRepository repo;

    public SeguimientoService(SeguimientoRepository repo) {
        this.repo = repo;
    }

    /**
     * REGLA 1. Una solicitud de prioridad alta queda identificada para atencion
     * preferente; las demas quedan registradas para atencion normal.
     */
    @Transactional
    public SeguimientoSolicitud registrarCreacion(SolicitudCreadaEvento e,
                                                  String topico, int particion, long offset, String key) {

        boolean preferente = e.prioridadNivel() <= NIVEL_PREFERENTE_MAXIMO;

        SeguimientoSolicitud s = base(e.eventId(), e.tipoEvento(), e.solicitudId(),
                                      topico, particion, offset, key);
        s.setOcurridoEn(e.ocurridoEn());
        s.setDecision(preferente ? ATENCION_PREFERENTE : ATENCION_NORMAL);
        s.setDetalle("prioridad " + e.prioridadNombre() + " (nivel " + e.prioridadNivel() + ")"
                     + (preferente ? " requiere atencion preferente" : " sigue el flujo normal"));
        s.setEstadoNuevo("CREADA");
        return guardarSiEsNuevo(s);
    }

    /**
     * REGLA 2. Cuando una solicitud pasa a resuelta o cerrada, el historial
     * indica que salio de atencion. Para los demas cambios validos registra
     * que continua en seguimiento, conservando el estado anterior y el nuevo.
     */
    @Transactional
    public SeguimientoSolicitud registrarCambioEstado(SolicitudEstadoEvento e,
                                                      String topico, int particion, long offset, String key) {

        boolean salida = ESTADOS_DE_SALIDA.contains(e.estadoNuevo());

        SeguimientoSolicitud s = base(e.eventId(), e.tipoEvento(), e.solicitudId(),
                                      topico, particion, offset, key);
        s.setOcurridoEn(e.ocurridoEn());
        s.setEstadoAnterior(e.estadoAnterior());
        s.setEstadoNuevo(e.estadoNuevo());
        s.setDecision(salida ? SALIO_DE_ATENCION : CONTINUA_EN_SEGUIMIENTO);
        s.setDetalle((e.estadoAnterior() == null ? "sin estado previo" : e.estadoAnterior())
                     + " -> " + e.estadoNuevo()
                     + (salida ? ": la solicitud sale de atencion" : ": continua en seguimiento"));
        return guardarSiEsNuevo(s);
    }

    private SeguimientoSolicitud base(String eventId, String tipo, Long solicitudId,
                                      String topico, int particion, long offset, String key) {
        SeguimientoSolicitud s = new SeguimientoSolicitud();
        s.setEventId(eventId);
        s.setTipoEvento(tipo);
        s.setSolicitudId(solicitudId);
        s.setTopico(topico);
        s.setParticion(particion);
        s.setOffsetKafka(offset);
        s.setMensajeKey(key);
        return s;
    }

    /**
     * La garantia de Kafka es al menos una vez: una reentrega del mismo evento
     * es posible. El eventId es unico en la tabla, asi que una reentrega no
     * duplica la fila. Es una mitigacion, no una garantia de exactamente una vez.
     */
    private SeguimientoSolicitud guardarSiEsNuevo(SeguimientoSolicitud s) {
        return repo.findByEventId(s.getEventId()).orElseGet(() -> repo.save(s));
    }
}
