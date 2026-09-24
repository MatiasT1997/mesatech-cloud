package com.mesatech.catalogo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogoControllerTest {

    @Autowired
    MockMvc mvc;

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
}
