package com.mesatech.catalogo;

import com.mesatech.catalogo.model.Categoria;
import com.mesatech.catalogo.publisher.CategoriaPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogoControllerTest {

    @Autowired
    MockMvc mvc;

    /** El broker no participa en las pruebas: se sustituye por un doble. */
    @MockBean
    CategoriaPublisher publicador;

    @Test
    void catalogoInicialContieneCategoriasYPrioridades() throws Exception {
        mvc.perform(get("/internal/catalogo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categorias.length()").value(4))
                .andExpect(jsonPath("$.prioridades[0].nombre").value("Critica"));
    }

    @Test
    void noPermiteCategoriaDuplicada() throws Exception {
        mvc.perform(post("/internal/catalogo/categorias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"hardware\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void validaCamposObligatorios() throws Exception {
        mvc.perform(post("/internal/catalogo/prioridades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    /** EP2: al crear una categoria se publica el evento y se devuelve su eventId. */
    @Test
    void alCrearCategoriaPublicaElEvento() throws Exception {
        given(publicador.publicarCategoriaCreada(any(Categoria.class)))
                .willReturn("3f2b7c18-5a64-4a1e-8d09-9f6b2c7d1e4a");

        mvc.perform(post("/internal/catalogo/categorias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Telefonia IP\",\"descripcion\":\"Anexos y centrales\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Event-Id", "3f2b7c18-5a64-4a1e-8d09-9f6b2c7d1e4a"))
                .andExpect(jsonPath("$.nombre").value("Telefonia IP"));

        verify(publicador).publicarCategoriaCreada(any(Categoria.class));
    }

    /** EP2: si el broker no confirma, la categoria QUEDA guardada y se responde 502. */
    @Test
    void siNoSeConfirmaLaPublicacionResponde502() throws Exception {
        given(publicador.publicarCategoriaCreada(any(Categoria.class)))
                .willThrow(new AmqpException("sin confirmacion"));

        mvc.perform(post("/internal/catalogo/categorias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Impresoras 3D\"}"))
                .andExpect(status().isBadGateway());
    }
}
