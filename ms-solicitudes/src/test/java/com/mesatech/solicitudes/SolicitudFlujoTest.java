package com.mesatech.solicitudes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesatech.solicitudes.model.EstadoSolicitud;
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

    @Test
    void reglaDelEnum() {
        assertThat(EstadoSolicitud.EN_PROCESO.puedePasarA(EstadoSolicitud.RESUELTA)).isTrue();
        assertThat(EstadoSolicitud.CREADA.puedePasarA(EstadoSolicitud.RESUELTA)).isFalse();
        assertThat(EstadoSolicitud.ASIGNADA.puedePasarA(EstadoSolicitud.RESUELTA)).isFalse();
        assertThat(EstadoSolicitud.CERRADA.siguientesPermitidos()).isEmpty();
    }
}
