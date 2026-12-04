package com.mesatech.catalogo.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Resultado de aplicar la regla de renombre a un evento consumido.
 * Se escribe en RDS Catalogo, que es el RDS propietario de este microservicio.
 */
@Entity
@Table(name = "seguimiento_prioridades",
       indexes = {@Index(name = "ix_segp_event", columnList = "event_id"),
                  @Index(name = "ix_segp_prioridad", columnList = "prioridad_id")})
public class SeguimientoPrioridad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36, unique = true)
    private String eventId;

    @Column(name = "tipo_evento", nullable = false, length = 60)
    private String tipoEvento;

    @Column(name = "prioridad_id", nullable = false)
    private Long prioridadId;

    @Column(name = "nombre_anterior", nullable = false, length = 40)
    private String nombreAnterior;

    @Column(name = "nombre_nuevo", nullable = false, length = 40)
    private String nombreNuevo;

    /** CORRECCION_FORMATO o REQUIERE_REVISION */
    @Column(nullable = false, length = 40)
    private String decision;

    @Column(length = 300)
    private String detalle;

    @Column(length = 80)
    private String topico;

    private Integer particion;

    @Column(name = "offset_kafka")
    private Long offsetKafka;

    @Column(name = "mensaje_key", length = 64)
    private String mensajeKey;

    @Column(name = "ocurrido_en")
    private Instant ocurridoEn;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn = Instant.now();

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public void setEventId(String v) { this.eventId = v; }
    public String getTipoEvento() { return tipoEvento; }
    public void setTipoEvento(String v) { this.tipoEvento = v; }
    public Long getPrioridadId() { return prioridadId; }
    public void setPrioridadId(Long v) { this.prioridadId = v; }
    public String getNombreAnterior() { return nombreAnterior; }
    public void setNombreAnterior(String v) { this.nombreAnterior = v; }
    public String getNombreNuevo() { return nombreNuevo; }
    public void setNombreNuevo(String v) { this.nombreNuevo = v; }
    public String getDecision() { return decision; }
    public void setDecision(String v) { this.decision = v; }
    public String getDetalle() { return detalle; }
    public void setDetalle(String v) { this.detalle = v; }
    public String getTopico() { return topico; }
    public void setTopico(String v) { this.topico = v; }
    public Integer getParticion() { return particion; }
    public void setParticion(Integer v) { this.particion = v; }
    public Long getOffsetKafka() { return offsetKafka; }
    public void setOffsetKafka(Long v) { this.offsetKafka = v; }
    public String getMensajeKey() { return mensajeKey; }
    public void setMensajeKey(String v) { this.mensajeKey = v; }
    public Instant getOcurridoEn() { return ocurridoEn; }
    public void setOcurridoEn(Instant v) { this.ocurridoEn = v; }
    public Instant getProcesadoEn() { return procesadoEn; }
}
