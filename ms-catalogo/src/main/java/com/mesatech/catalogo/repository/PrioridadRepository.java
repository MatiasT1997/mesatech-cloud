package com.mesatech.catalogo.repository;

import com.mesatech.catalogo.model.Prioridad;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrioridadRepository extends JpaRepository<Prioridad, Long> {
    boolean existsByNombreIgnoreCase(String nombre);
}
