package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.dto.Dtos.CambioEstado;
import com.mesatech.solicitudes.dto.Dtos.CrearSolicitud;
import com.mesatech.solicitudes.dto.Dtos.Usuario;
import com.mesatech.solicitudes.model.EstadoSolicitud;
import com.mesatech.solicitudes.model.HistorialEstado;
import com.mesatech.solicitudes.model.Solicitud;
import com.mesatech.solicitudes.repository.HistorialRepository;
import com.mesatech.solicitudes.repository.SolicitudRepository;
import com.mesatech.solicitudes.service.eventos.EventosInternos.EstadoCambiado;
import com.mesatech.solicitudes.service.eventos.EventosInternos.SolicitudCreada;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class SolicitudService {

    private static final Sort RECIENTES = Sort.by(Sort.Direction.DESC, "fechaCreacion");

    private final SolicitudRepository solicitudes;
    private final HistorialRepository historial;
    private final CategoriaLocalService categoriasLocales;
    private final ApplicationEventPublisher eventos;

    public SolicitudService(SolicitudRepository solicitudes, HistorialRepository historial,
                            CategoriaLocalService categoriasLocales,
                            ApplicationEventPublisher eventos) {
        this.solicitudes = solicitudes;
        this.historial = historial;
        this.categoriasLocales = categoriasLocales;
        this.eventos = eventos;
    }

    @Transactional
    public Solicitud crear(CrearSolicitud req, Usuario usuario) {

        // EP2: la categoria se valida contra la COPIA LOCAL en RDS Solicitudes,
        // que llego por mensajeria. Nunca se consulta el RDS de Catalogo.
        if (!categoriasLocales.existe(req.categoriaId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La categoria " + req.categoriaId() + " todavia no esta disponible en este "
                    + "servicio. Si se acaba de crear en Catalogo, su evento aun no ha sido "
                    + "consumido desde la cola.");
        }

        Solicitud s = new Solicitud();
        s.setTitulo(req.titulo().trim());
        s.setDescripcion(req.descripcion().trim());
        s.setCategoriaId(req.categoriaId());
        s.setPrioridadId(req.prioridadId());
        s.setSolicitanteId(usuario.id());
        s.setSolicitanteNombre(usuario.nombre());
        s.setSolicitanteEmail(usuario.email());
        s.setEstado(EstadoSolicitud.CREADA);
        Solicitud guardada = solicitudes.save(s);
        historial.save(new HistorialEstado(guardada, null, EstadoSolicitud.CREADA,
                "Solicitud creada", usuario.id(), usuario.nombre()));

        // EP3: la operacion de negocio origina el evento. Se publica DESPUES del
        // commit (ver PublicadorTrasCommit), nunca dentro de la transaccion.
        eventos.publishEvent(new SolicitudCreada(guardada));
        return guardada;
    }

    @Transactional(readOnly = true)
    public List<Solicitud> delUsuario(String usuarioId) {
        return solicitudes.findBySolicitanteId(usuarioId, RECIENTES);
    }

    @Transactional(readOnly = true)
    public List<Solicitud> listar(EstadoSolicitud estado, String operadorId) {
        if (estado != null) return solicitudes.findByEstado(estado, RECIENTES);
        if (operadorId != null) return solicitudes.findByOperadorId(operadorId, RECIENTES);
        return solicitudes.findAll(RECIENTES);
    }

    @Transactional(readOnly = true)
    public Solicitud obtener(Long id) {
        return solicitudes.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud " + id + " no existe"));
    }

    @Transactional(readOnly = true)
    public List<HistorialEstado> historial(Long id) {
        obtener(id);
        return historial.findBySolicitudIdOrderByFechaAsc(id);
    }

    @Transactional
    public Solicitud cambiarEstado(Long id, CambioEstado req, Usuario usuario) {
        Solicitud s = obtener(id);
        EstadoSolicitud actual = s.getEstado();
        EstadoSolicitud destino = req.estado();

        if (!actual.puedePasarA(destino)) {
            String detalle = destino == EstadoSolicitud.RESUELTA
                    ? "Una solicitud solo puede pasar a RESUELTA si esta EN_PROCESO"
                    : "Transicion no permitida";
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    detalle + " (" + actual + " -> " + destino + "). Permitidos: " + actual.siguientesPermitidos());
        }

        if (destino == EstadoSolicitud.ASIGNADA) {
            s.setOperadorId(usuario.id());
            s.setOperadorNombre(usuario.nombre());
        }

        s.setEstado(destino);
        Solicitud guardada = solicitudes.save(s);
        historial.save(new HistorialEstado(guardada, actual, destino,
                req.comentario(), usuario.id(), usuario.nombre()));

        // EP3: el cambio de estado valido origina su evento, tras el commit.
        eventos.publishEvent(new EstadoCambiado(guardada, actual.name(),
                                                req.comentario(), usuario.id()));
        return guardada;
    }
}
