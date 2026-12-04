package com.mesatech.catalogo.service;

import com.mesatech.catalogo.dto.eventos.PrioridadRenombradaEvento;
import com.mesatech.catalogo.model.SeguimientoPrioridad;
import com.mesatech.catalogo.repository.SeguimientoPrioridadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;

/**
 * REGLA 3. Un cambio de nombre que va mas alla de mayusculas o espacios
 * requiere revision del catalogo. Una diferencia solo de mayusculas o espacios
 * se registra como correccion de formato.
 */
@Service
public class SeguimientoPrioridadService {

    public static final String CORRECCION_FORMATO = "CORRECCION_FORMATO";
    public static final String REQUIERE_REVISION  = "REQUIERE_REVISION";

    private final SeguimientoPrioridadRepository repo;

    public SeguimientoPrioridadService(SeguimientoPrioridadRepository repo) {
        this.repo = repo;
    }

    /**
     * Normaliza para comparar: recorta los extremos, colapsa los espacios
     * internos y pasa a minusculas. No elimina acentos a proposito: cambiar
     * "Critica" por "Critica con tilde" SI es un cambio de nombre real y debe
     * ir a revision.
     */
    static String normalizar(String s) {
        if (s == null) return "";
        String limpio = Normalizer.normalize(s, Normalizer.Form.NFC);
        return limpio.trim().replaceAll("\\s+", " ").toLowerCase();
    }

    @Transactional
    public SeguimientoPrioridad registrar(PrioridadRenombradaEvento e,
                                          String topico, int particion, long offset, String key) {

        boolean soloFormato = normalizar(e.nombreAnterior()).equals(normalizar(e.nombreNuevo()));

        SeguimientoPrioridad s = new SeguimientoPrioridad();
        s.setEventId(e.eventId());
        s.setTipoEvento(e.tipoEvento());
        s.setPrioridadId(e.prioridadId());
        s.setNombreAnterior(e.nombreAnterior());
        s.setNombreNuevo(e.nombreNuevo());
        s.setTopico(topico);
        s.setParticion(particion);
        s.setOffsetKafka(offset);
        s.setMensajeKey(key);
        s.setOcurridoEn(e.ocurridoEn());
        s.setDecision(soloFormato ? CORRECCION_FORMATO : REQUIERE_REVISION);
        s.setDetalle(soloFormato
                ? "\"" + e.nombreAnterior() + "\" y \"" + e.nombreNuevo()
                  + "\" difieren solo en mayusculas o espacios: correccion de formato"
                : "\"" + e.nombreAnterior() + "\" cambio a \"" + e.nombreNuevo()
                  + "\": el catalogo debe revisar el cambio");

        // El eventId es unico: una reentrega no duplica la fila.
        return repo.findByEventId(e.eventId()).orElseGet(() -> repo.save(s));
    }
}
