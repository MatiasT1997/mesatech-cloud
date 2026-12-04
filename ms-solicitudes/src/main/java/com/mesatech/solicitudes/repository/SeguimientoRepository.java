package com.mesatech.solicitudes.repository;

import com.mesatech.solicitudes.model.SeguimientoSolicitud;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeguimientoRepository extends JpaRepository<SeguimientoSolicitud, Long> {

    Optional<SeguimientoSolicitud> findByEventId(String eventId);

    List<SeguimientoSolicitud> findBySolicitudId(Long solicitudId, Sort sort);

    boolean existsByEventId(String eventId);
}
