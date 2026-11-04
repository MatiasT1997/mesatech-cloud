package com.mesatech.solicitudes.service;

import com.mesatech.solicitudes.dto.CategoriaCreadaEvento;
import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.repository.CategoriaLocalRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Guarda y consulta la copia local de categorias recibida por mensajeria. */
@Service
public class CategoriaLocalService {

    private final CategoriaLocalRepository repositorio;

    public CategoriaLocalService(CategoriaLocalRepository repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * La clave primaria es el categoriaId de origen, de modo que una reentrega
     * del mismo evento actualiza la fila en lugar de duplicarla. Esto NO es una
     * garantia de procesamiento exactamente una vez, solo evita el duplicado.
     */
    @Transactional
    public CategoriaLocal guardar(CategoriaCreadaEvento evento) {
        CategoriaLocal copia = repositorio.findById(evento.categoriaId())
                .orElseGet(CategoriaLocal::new);

        copia.setCategoriaId(evento.categoriaId());
        copia.setNombre(evento.nombre());
        copia.setDescripcion(evento.descripcion());
        copia.setActiva(evento.activa() == null || evento.activa());
        copia.setEventId(evento.eventId());
        copia.setTipoEvento(evento.tipoEvento());
        copia.setFechaEvento(evento.fechaEvento());
        copia.setRecibidoEn(Instant.now());

        return repositorio.save(copia);
    }

    @Transactional(readOnly = true)
    public List<CategoriaLocal> listar() {
        return repositorio.findAll(Sort.by("nombre"));
    }

    @Transactional(readOnly = true)
    public boolean existe(Long categoriaId) {
        return categoriaId != null && repositorio.existsById(categoriaId);
    }
}
