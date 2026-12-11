package com.tp.donatrack.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La documentacion de la API (Swagger UI y OpenAPI) es publica: se abre sin token.
 * El resto de los endpoints sigue protegido.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentacionApiPublicaTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void swaggerUiSeAbreSinToken() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void elOpenApiSeDescargaSinTokenConTituloDelServicio() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("DonaTrack - donatrack"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void losEndpointsDeNegocioSiguenProtegidos() throws Exception {
        mvc.perform(get("/donaciones")).andExpect(status().isUnauthorized());
        mvc.perform(get("/donantes/me")).andExpect(status().isUnauthorized());
    }
}
