// Tests d'intégration du CRUD produits (lab étape 15) : MockMvc + H2, chaque test annulé par rollback
package com.example.productapi;

import com.example.productapi.model.Product;
import com.example.productapi.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vérifie chaque endpoint de {@code /api/products} (cas nominal et cas d'erreur) avec la clé API valide.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductControllerTest {

    /** Valeur d'en-tête correspondant à app.api-key du profil test. */
    private static final String VALID_AUTHORIZATION = "Bearer test-api-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    private Product laptop;
    private Product souris;

    /**
     * Jeu de données recréé avant chaque test (le rollback de @Transactional l'efface ensuite).
     */
    @BeforeEach
    void setUp() {
        laptop = productRepository.save(
                new Product("Laptop Dell XPS 13", "Ultrabook 13 pouces", new BigDecimal("12990.00"), 15));
        souris = productRepository.save(
                new Product("Souris Logitech MX Master", null, new BigDecimal("899.00"), 40));
        productRepository.save(
                new Product("Clavier mécanique Keychron", "Clavier switches brown", new BigDecimal("1250.00"), 25));
    }

    // ── Lecture ──────────────────────────────────────────

    @Test
    void lister_retourne200EtTousLesProduitsTriesParId() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(laptop.getId()))
                .andExpect(jsonPath("$[0].price").value(12990.0))
                .andExpect(jsonPath("$[1].description").value(nullValue()));
    }

    @Test
    void lister_avecFiltreNom_estInsensibleALaCasse() throws Exception {
        mockMvc.perform(get("/api/products").param("name", "LOGITECH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(souris.getId()));

        // Un filtre sans correspondance renvoie une liste vide, pas une 404
        mockMvc.perform(get("/api/products").param("name", "iphone"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void recuperer_produitExistant_retourne200() throws Exception {
        mockMvc.perform(get("/api/products/{id}", laptop.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(laptop.getId()))
                .andExpect(jsonPath("$.name").value("Laptop Dell XPS 13"))
                .andExpect(jsonPath("$.quantity").value(15));
    }

    @Test
    void recuperer_produitInexistant_retourne404() throws Exception {
        mockMvc.perform(get("/api/products/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Produit introuvable avec l'id 999999"));
    }

    @Test
    void recuperer_idNonNumerique_retourne400() throws Exception {
        mockMvc.perform(get("/api/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Paramètre invalide : id"));
    }

    // ── Création ─────────────────────────────────────────

    @Test
    void creer_produitValide_retourne201AvecLocation() throws Exception {
        String body = """
                {"name": "Casque Sony WH-1000XM5", "description": "Casque Bluetooth", "price": 79.99, "quantity": 5}
                """;

        mockMvc.perform(withKey(post("/api/products")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, matchesPattern(".*/api/products/\\d+$")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.price").value(79.99))
                .andExpect(jsonPath("$.quantity").value(5));

        assertThat(productRepository.count()).isEqualTo(4);
    }

    @Test
    void creer_sansQuantiteNiDescription_appliqueLesValeursParDefaut() throws Exception {
        mockMvc.perform(withKey(post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Câble USB-C\", \"price\": 9.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(0))
                .andExpect(jsonPath("$", hasKey("description")))
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    @Test
    void creer_donneesInvalides_retourne400AvecErreursParChamp() throws Exception {
        mockMvc.perform(withKey(post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"  \", \"price\": -1, \"quantity\": -3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Données invalides"))
                .andExpect(jsonPath("$.errors.name").value("Le nom est obligatoire"))
                .andExpect(jsonPath("$.errors.price").value("Le prix doit être supérieur ou égal à 0"))
                .andExpect(jsonPath("$.errors.quantity").exists());

        assertThat(productRepository.count()).isEqualTo(3);
    }

    @Test
    void creer_prixNonNumerique_retourne400SurLeChampPrix() throws Exception {
        mockMvc.perform(withKey(post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Webcam\", \"price\": \"gratuit\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").value("Type de valeur invalide"));
    }

    // ── Modification (PUT) ───────────────────────────────

    @Test
    void modifier_produitExistant_remplaceTousLesChamps() throws Exception {
        mockMvc.perform(withKey(put("/api/products/{id}", laptop.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Laptop Dell XPS 15\", \"price\": 15990.5, \"quantity\": 7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(laptop.getId()))
                .andExpect(jsonPath("$.name").value("Laptop Dell XPS 15"))
                .andExpect(jsonPath("$.price").value(15990.5))
                .andExpect(jsonPath("$.quantity").value(7))
                // PUT = remplacement complet : la description absente du corps devient null
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    @Test
    void modifier_produitInexistant_retourne404() throws Exception {
        mockMvc.perform(withKey(put("/api/products/{id}", 999999))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Fantôme\", \"price\": 1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ── Suppression ──────────────────────────────────────

    @Test
    void supprimer_produitExistant_retourne204PuisIntrouvable() throws Exception {
        mockMvc.perform(withKey(delete("/api/products/{id}", laptop.getId())))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/{id}", laptop.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void supprimer_produitInexistant_retourne404() throws Exception {
        mockMvc.perform(withKey(delete("/api/products/{id}", 999999)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Produit introuvable avec l'id 999999"));
    }

    // ── Modification du prix (PATCH, exercice 1) ─────────

    @Test
    void modifierPrix_valide_retourne200EtNeChangeQueLePrix() throws Exception {
        mockMvc.perform(withKey(patch("/api/products/{id}/price", souris.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 99.90}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(99.9))
                .andExpect(jsonPath("$.name").value("Souris Logitech MX Master"))
                .andExpect(jsonPath("$.quantity").value(40));
    }

    @Test
    void modifierPrix_negatifOuAbsent_retourne400() throws Exception {
        mockMvc.perform(withKey(patch("/api/products/{id}/price", souris.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": -5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").value("Le prix doit être supérieur ou égal à 0"));

        mockMvc.perform(withKey(patch("/api/products/{id}/price", souris.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").value("Le prix est obligatoire"));
    }

    @Test
    void modifierPrix_produitInexistant_retourne404() throws Exception {
        mockMvc.perform(withKey(patch("/api/products/{id}/price", 999999))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 10}"))
                .andExpect(status().isNotFound());
    }

    /**
     * Ajoute l'en-tête Authorization attendu par l'intercepteur de clé API.
     */
    private MockHttpServletRequestBuilder withKey(MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, VALID_AUTHORIZATION);
    }
}
