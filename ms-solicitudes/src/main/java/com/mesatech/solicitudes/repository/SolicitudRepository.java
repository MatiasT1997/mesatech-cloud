package com.mesatech.solicitudes.repository;

import com.mesatech.solicitudes.model.EstadoSolicitud;
import com.mesatech.solicitudes.model.Solicitud;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {
    List<Solicitud> findBySolicitanteId(String solicitanteId, Sort sort);
    List<Solicitud> findByEstado(EstadoSolicitud estado, Sort sort);
    List<Solicitud> findByOperadorId(String operadorId, Sort sort);
}
