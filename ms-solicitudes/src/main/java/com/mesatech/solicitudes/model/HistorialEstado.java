package com.mesatech.solicitudes.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.Instant;

/** Trazabilidad: cada cambio de estado y la atencion registrada por el operador. */
@Entity
@Table(name = "historial_estados")
public class HistorialEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitud_id")
    private Solicitud solicitud;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EstadoSolicitud estadoAnterior;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSolicitud estadoNuevo;

    @Column(length = 1000)
    private String comentario;

    @Column(nullable = false, length = 64)
    private String usuarioId;

    @Column(length = 150)
    private String usuarioNombre;

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    public HistorialEstado() {}

    public HistorialEstado(Solicitud solicitud, EstadoSolicitud anterior, EstadoSolicitud nuevo,
                           String comentario, String usuarioId, String usuarioNombre) {
        this.solicitud = solicitud;
        this.estadoAnterior = anterior;
        this.estadoNuevo = nuevo;
        this.comentario = comentario;
        this.usuarioId = usuarioId;
        this.usuarioNombre = usuarioNombre;
    }

    public Long getId() { return id; }
    public Solicitud getSolicitud() { return solicitud; }
    public EstadoSolicitud getEstadoAnterior() { return estadoAnterior; }
    public EstadoSolicitud getEstadoNuevo() { return estadoNuevo; }
    public String getComentario() { return comentario; }
    public String getUsuarioId() { return usuarioId; }
    public String getUsuarioNombre() { return usuarioNombre; }
    public Instant getFecha() { return fecha; }
}
