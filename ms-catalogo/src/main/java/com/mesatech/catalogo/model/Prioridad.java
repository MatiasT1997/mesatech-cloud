package com.mesatech.catalogo.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "prioridades")
public class Prioridad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 40)
    @Column(nullable = false, unique = true, length = 40)
    private String nombre;

    /** 1 = mas urgente. Se usa para ordenar. */
    @NotNull
    @Min(1) @Max(10)
    @Column(nullable = false)
    private Integer nivel;

    /** Tiempo objetivo de respuesta en horas (SLA referencial). */
    @Min(1)
    private Integer slaHoras;

    public Prioridad() {}

    public Prioridad(String nombre, Integer nivel, Integer slaHoras) {
        this.nombre = nombre;
        this.nivel = nivel;
        this.slaHoras = slaHoras;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Integer getNivel() { return nivel; }
    public void setNivel(Integer nivel) { this.nivel = nivel; }
    public Integer getSlaHoras() { return slaHoras; }
    public void setSlaHoras(Integer slaHoras) { this.slaHoras = slaHoras; }
}
