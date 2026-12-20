// Tests des endpoints techniques : santé (actuator) et spécification OpenAPI générée par springdoc
package com.example.productapi;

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
 * Vérifie que le healthcheck Docker et la documentation OpenAPI répondent correctement.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiInfrastructureTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void actuatorHealth_retourneUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void specificationOpenApi_contientInfosEtSecuriteSurLesEcritures() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Product API – Spring Boot"))
                .andExpect(jsonPath("$.info.version").value("1.0"))
                .andExpect(jsonPath("$.components.securitySchemes.apiKeyAuth.scheme").value("bearer"))
                // La clé est exigée en écriture (POST) mais pas en lecture (GET)
                .andExpect(jsonPath("$.paths['/api/products'].post.security[0].apiKeyAuth").exists())
                .andExpect(jsonPath("$.paths['/api/products'].get.security").doesNotExist());
    }
}
