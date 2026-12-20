// DTO de sortie : ce que l'API renvoie pour un produit (sans les dates techniques)
package com.example.productapi.dto;

import com.example.productapi.model.Product;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Représentation JSON d'un produit ; le prix est un nombre JSON (double) et non une chaîne.
 */
@Schema(description = "Produit renvoyé par l'API")
public record ProductResponse(
        @Schema(description = "Identifiant généré par la base", example = "1")
        Long id,

        @Schema(description = "Nom du produit", example = "Casque Sony WH-1000XM5")
        String name,

        @Schema(description = "Description (peut être null)", example = "Casque Bluetooth à réduction de bruit",
                nullable = true)
        String description,

        @Schema(description = "Prix unitaire", example = "79.99")
        double price,

        @Schema(description = "Quantité en stock", example = "30")
        int quantity
) {

    /**
     * Convertit une entité JPA en DTO de sortie.
     */
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getName(), p.getDescription(),
                p.getPrice().doubleValue(), p.getQuantity());
    }
}
