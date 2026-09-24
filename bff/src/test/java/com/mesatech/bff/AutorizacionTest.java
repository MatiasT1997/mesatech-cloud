package com.mesatech.bff;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesatech.bff.client.CatalogoClient;
import com.mesatech.bff.client.SolicitudesClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de autorizacion del BFF sin Entra ID real: el token se simula con jwt().
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "ENTRA_TENANT_ID=00000000-0000-0000-0000-000000000000",
        "ENTRA_API_AUDIENCE=11111111-1111-1111-1111-111111111111"
})
class AutorizacionTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockBean SolicitudesClient solicitudes;
    @MockBean CatalogoClient catalogo;

    private RequestPostProcessor usuario(String rol, String... scopes) {
        List<GrantedAuthority> auth = new java.util.ArrayList<>();
        auth.add(new SimpleGrantedAuthority("ROLE_" + rol));
        for (String s : scopes) auth.add(new SimpleGrantedAuthority("SCOPE_" + s));
        return jwt().jwt(j -> j.claim("oid", "oid-" + rol).claim("name", rol)
                        .claim("roles", List.of(rol)))
                .authorities(auth);
    }

    @Test
    void sinTokenRetorna401() throws Exception {
        mvc.perform(get("/v1/solicitudes/mias")).andExpect(status().isUnauthorized());
    }

    @Test
    void clienteNoPuedeVerTodasLasSolicitudes() throws Exception {
        mvc.perform(get("/v1/solicitudes").with(usuario("Cliente", "Solicitudes.Gestionar")))
                .andExpect(status().isForbidden());
    }

    @Test
    void operadorPuedeVerTodasLasSolicitudes() throws Exception {
        when(solicitudes.listar(any(), any())).thenReturn(mapper.createArrayNode());
        mvc.perform(get("/v1/solicitudes").with(usuario("Operador", "Solicitudes.Gestionar")))
                .andExpect(status().isOk());
    }

    @Test
    void sinScopeRetorna403() throws Exception {
        mvc.perform(get("/v1/solicitudes/mias").with(usuario("Cliente")))
                .andExpect(status().isForbidden());
    }

    @Test
    void soloAdministradorGestionaCatalogo() throws Exception {
        String body = "{\"nombre\":\"Impresoras\"}";
        mvc.perform(post("/v1/catalogo/categorias").with(usuario("Operador", "Catalogo.Administrar"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        when(catalogo.crear(any(), any())).thenReturn(mapper.createObjectNode().put("id", 9));
        mvc.perform(post("/v1/catalogo/categorias").with(usuario("Administrador", "Catalogo.Administrar"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }
}
