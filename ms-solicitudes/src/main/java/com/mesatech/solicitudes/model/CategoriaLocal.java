package com.mesatech.solicitudes.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * EP2: COPIA LOCAL de una categoria del servicio de Catalogo.
 *
 * Vive en RDS Solicitudes. Este microservicio NUNCA consulta la base de datos
 * de Catalogo: la unica via de entrada de estos datos es el evento que llega
 * por RabbitMQ.
 *
 * La clave primaria es el id ORIGINAL de la categoria en RDS Catalogo, no una
 * clave autogenerada. Asi la referencia de origen queda conservada, que es lo
 * que permite relacionar la copia con el registro original.
 */
@Entity
@Table(name = "categorias_catalogo")
public class CategoriaLocal {

    /** id original en RDS Catalogo (campo categoriaId del evento). */
    @Id
    @Column(name = "categoria_id")
    private Long categoriaId;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(length = 255)
    private String descripcion;

    @Column(nullable = false)
    private boolean activa = true;

    /** Identificador del evento que trajo esta copia: trazabilidad hacia el publicador. */
    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(name = "tipo_evento", nullable = false, length = 60)
    private String tipoEvento;

    /** Instante en que el publicador emitio el evento. */
    @Column(name = "fecha_evento", nullable = false)
    private Instant fechaEvento;

    /** Instante en que este microservicio lo persistio: mide el retraso del flujo asincrono. */
    @Column(name = "recibido_en", nullable = false)
    private Instant recibidoEn = Instant.now();

    public CategoriaLocal() {}

    public Long getCategoriaId() { return categoriaId; }
    public void setCategoriaId(Long categoriaId) { this.categoriaId = categoriaId; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public boolean isActiva() { return activa; }
    public void setActiva(boolean activa) { this.activa = activa; }
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getTipoEvento() { return tipoEvento; }
    public void setTipoEvento(String tipoEvento) { this.tipoEvento = tipoEvento; }
    public Instant getFechaEvento() { return fechaEvento; }
    public void setFechaEvento(Instant fechaEvento) { this.fechaEvento = fechaEvento; }
    public Instant getRecibidoEn() { return recibidoEn; }
    public void setRecibidoEn(Instant recibidoEn) { this.recibidoEn = recibidoEn; }
}
