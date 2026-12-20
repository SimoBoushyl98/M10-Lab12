// Tests de la protection par clé API (exercice 2) : 401 sans clé ou avec une mauvaise clé
package com.example.productapi;

import com.example.productapi.model.Product;
import com.example.productapi.repository.ProductRepository;
import com.example.productapi.security.ApiKeyInterceptor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Le profil test définit app.api-key=test-api-key : les écritures sans cette clé doivent être refusées.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiKeySecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void creer_sansCle_retourne401EtNeCreeRien() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Sans clé\", \"price\": 10}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Clé API manquante ou invalide"));

        assertThat(productRepository.count()).isZero();
    }

    @Test
    void supprimer_avecMauvaiseCle_retourne401EtConserveLeProduit() throws Exception {
        Product product = productRepository.save(new Product("Tapis de souris", null, new BigDecimal("15.00"), 3));

        mockMvc.perform(delete("/api/products/{id}", product.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer mauvaise-cle"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Clé API manquante ou invalide"));

        assertThat(productRepository.existsById(product.getId())).isTrue();
    }

    @Test
    void lecture_sansCle_resteAutorisee() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk());
    }

    @Test
    void cleVide_desactiveLeControle() throws Exception {
        // Test unitaire de l'intercepteur : sans clé configurée (cas du lab de charge), toute écriture passe
        ApiKeyInterceptor interceptor = new ApiKeyInterceptor("", new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("DELETE", "/api/products/1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }
}
