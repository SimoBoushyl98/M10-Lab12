// Corps JSON commun à toutes les réponses d'erreur (4xx / 5xx)
package com.example.productapi.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * Erreur renvoyée par l'API : {@code errors} n'apparaît que pour les erreurs de validation (400).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
// Exemple au niveau du record : posé sur le champ Map, springdoc le recopierait aussi dans chaque valeur
@Schema(description = "Réponse d'erreur",
        example = "{\"status\": 400, \"message\": \"Données invalides\", "
                + "\"errors\": {\"name\": \"Le nom est obligatoire\"}}")
public record ErrorResponse(
        @Schema(description = "Code HTTP", example = "404")
        int status,

        @Schema(description = "Message lisible (en français)", example = "Produit introuvable avec l'id 42")
        String message,

        @Schema(description = "Message d'erreur par champ, absent sauf pour les erreurs de validation")
        Map<String, String> errors
) {

    /**
     * Erreur simple, sans détail par champ.
     */
    public static ErrorResponse of(int status, String message) {
        return new ErrorResponse(status, message, null);
    }
}
