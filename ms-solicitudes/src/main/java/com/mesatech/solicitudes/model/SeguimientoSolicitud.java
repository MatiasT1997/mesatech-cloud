package com.mesatech.solicitudes.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Resultado de aplicar una regla de negocio a un evento consumido.
 *
 * Guarda tanto la decision como las coordenadas del mensaje en Kafka
 * (topico, particion, offset, key). Con eso un operador puede tomar un
 * eventId del log y encontrar aqui su efecto, que es lo que pide la
 * evaluacion.
 */
@Entity
@Table(name = "seguimiento_solicitudes",
       indexes = {@Index(name = "ix_seg_event", columnList = "event_id"),
                  @Index(name = "ix_seg_solicitud", columnList = "solicitud_id")})
public class SeguimientoSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36, unique = true)
    private String eventId;

    @Column(name = "tipo_evento", nullable = false, length = 60)
    private String tipoEvento;

    @Column(name = "solicitud_id", nullable = false)
    private Long solicitudId;

    /** ATENCION_PREFERENTE, ATENCION_NORMAL, SALIO_DE_ATENCION, CONTINUA_EN_SEGUIMIENTO */
    @Column(nullable = false, length = 40)
    private String decision;

    @Column(length = 300)
    private String detalle;

    @Column(name = "estado_anterior", length = 20)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", length = 20)
    private String estadoNuevo;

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
    public Long getSolicitudId() { return solicitudId; }
    public void setSolicitudId(Long v) { this.solicitudId = v; }
    public String getDecision() { return decision; }
    public void setDecision(String v) { this.decision = v; }
    public String getDetalle() { return detalle; }
    public void setDetalle(String v) { this.detalle = v; }
    public String getEstadoAnterior() { return estadoAnterior; }
    public void setEstadoAnterior(String v) { this.estadoAnterior = v; }
    public String getEstadoNuevo() { return estadoNuevo; }
    public void setEstadoNuevo(String v) { this.estadoNuevo = v; }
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
