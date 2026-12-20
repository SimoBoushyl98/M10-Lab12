// Métadonnées OpenAPI de l'API et déclaration du schéma de sécurité "apiKeyAuth"
package com.example.productapi.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration springdoc : titre, version, description et authentification par clé API.
 */
@Configuration
public class OpenApiConfig {

    /** Nom du schéma de sécurité, référencé par {@code @SecurityRequirement} dans le contrôleur. */
    public static final String SECURITY_SCHEME = "apiKeyAuth";

    /**
     * Document OpenAPI de base, complété automatiquement par springdoc à partir des contrôleurs.
     */
    @Bean
    public OpenAPI productOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Product API – Spring Boot")
                        .version("1.0")
                        .description("Gestion des produits avec Spring Boot"))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .description("Clé API envoyée dans l'en-tête `Authorization: Bearer <API_KEY>` "
                                        + "(exigée pour POST, PUT, PATCH et DELETE quand API_KEY est définie)")));
    }
}
