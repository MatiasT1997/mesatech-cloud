package com.mesatech.solicitudes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesatech.solicitudes.model.CategoriaLocal;
import com.mesatech.solicitudes.model.EstadoSolicitud;
import com.mesatech.solicitudes.repository.CategoriaLocalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SolicitudFlujoTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CategoriaLocalRepository categoriasLocales;

    /**
     * EP2: crear una solicitud exige que la categoria ya exista como copia
     * local. En produccion esa copia llega por la cola; en las pruebas se
     * siembra directamente para no depender de un broker.
     */
    @BeforeEach
    void sembrarCopiaLocalDeCategoria() {
        if (!categoriasLocales.existsById(1L)) {
            CategoriaLocal c = new CategoriaLocal();
            c.setCategoriaId(1L);
            c.setNombre("Hardware");
            c.setDescripcion("Equipos, impresoras y perifericos");
            c.setActiva(true);
            c.setEventId("00000000-0000-0000-0000-000000000001");
            c.setTipoEvento("categoria.creada");
            c.setFechaEvento(java.time.Instant.parse("2026-11-05T00:00:00Z"));
            categoriasLocales.save(c);
        }
    }

    private long crear() throws Exception {
        String body = mvc.perform(post("/internal/solicitudes")
                        .header("X-User-Id", "oid-cliente")
                        .header("X-User-Name", "Cliente Demo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Impresora\",\"descripcion\":\"No imprime\",\"categoriaId\":1,\"prioridadId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("CREADA"))
                .andReturn().getResponse().getContentAsString();
        JsonNode n = json.readTree(body);
        return n.get("id").asLong();
    }

    private void cambiar(long id, String estado, int esperado) throws Exception {
        mvc.perform(patch("/internal/solicitudes/" + id + "/estado")
                        .header("X-User-Id", "oid-operador")
                        .header("X-User-Name", "Operador Demo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"" + estado + "\",\"comentario\":\"test\"}"))
                .andExpect(status().is(esperado));
    }

    @Test
    void noPermiteResolverSiNoEstaEnProceso() throws Exception {
        long id = crear();
        cambiar(id, "RESUELTA", 409);
        cambiar(id, "ASIGNADA", 200);
        cambiar(id, "RESUELTA", 409);
    }

    @Test
    void flujoCompletoYHistorial() throws Exception {
        long id = crear();
        cambiar(id, "ASIGNADA", 200);
        cambiar(id, "EN_PROCESO", 200);
        cambiar(id, "RESUELTA", 200);
        cambiar(id, "CERRADA", 200);
        cambiar(id, "CANCELADA", 409);

        mvc.perform(get("/internal/solicitudes/" + id))
                .andExpect(jsonPath("$.operadorId").value("oid-operador"))
                .andExpect(jsonPath("$.estado").value("CERRADA"));
        mvc.perform(get("/internal/solicitudes/" + id + "/historial"))
                .andExpect(jsonPath("$.length()").value(5));
        mvc.perform(get("/internal/solicitudes/usuario/oid-cliente"))
                .andExpect(status().isOk());
    }

    /** EP2: sin copia local de la categoria, la solicitud no se puede registrar. */
    @Test
    void rechazaCategoriaQueAunNoLlegoPorLaCola() throws Exception {
        mvc.perform(post("/internal/solicitudes")
                        .header("X-User-Id", "oid-cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Prueba\",\"descripcion\":\"x\",\"categoriaId\":9999,\"prioridadId\":2}"))
                .andExpect(status().isConflict());
    }

    @Test
    void reglaDelEnum() {
        assertThat(EstadoSolicitud.EN_PROCESO.puedePasarA(EstadoSolicitud.RESUELTA)).isTrue();
        assertThat(EstadoSolicitud.CREADA.puedePasarA(EstadoSolicitud.RESUELTA)).isFalse();
        assertThat(EstadoSolicitud.ASIGNADA.puedePasarA(EstadoSolicitud.RESUELTA)).isFalse();
        assertThat(EstadoSolicitud.CERRADA.siguientesPermitidos()).isEmpty();
    }
}
