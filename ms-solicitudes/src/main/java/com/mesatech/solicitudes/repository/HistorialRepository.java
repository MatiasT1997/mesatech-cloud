package com.mesatech.solicitudes.repository;

import com.mesatech.solicitudes.model.HistorialEstado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistorialRepository extends JpaRepository<HistorialEstado, Long> {
    List<HistorialEstado> findBySolicitudIdOrderByFechaAsc(Long solicitudId);
}
