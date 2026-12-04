package com.mesatech.catalogo.repository;

import com.mesatech.catalogo.model.SeguimientoPrioridad;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeguimientoPrioridadRepository extends JpaRepository<SeguimientoPrioridad, Long> {

    Optional<SeguimientoPrioridad> findByEventId(String eventId);

    List<SeguimientoPrioridad> findByPrioridadId(Long prioridadId, Sort sort);
}
