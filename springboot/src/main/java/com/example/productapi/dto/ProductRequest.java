// DTO d'entrée pour la création (POST) et le remplacement complet (PUT) d'un produit
package com.example.productapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Corps JSON attendu en POST / PUT. Les contraintes reprennent le contrat commun aux trois API.
 */
@Schema(description = "Données d'un produit à créer ou à remplacer")
public record ProductRequest(

        @Schema(description = "Nom du produit", example = "Casque Sony WH-1000XM5")
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 255, message = "Le nom ne doit pas dépasser 255 caractères")
        String name,

        @Schema(description = "Description libre (facultative)", example = "Casque Bluetooth à réduction de bruit",
                nullable = true)
        String description,

        // Le plafond correspond à la capacité de la colonne DECIMAL(10,2) : au-delà MySQL refuserait la valeur
        @Schema(description = "Prix unitaire, supérieur ou égal à 0", example = "79.99")
        @NotNull(message = "Le prix est obligatoire")
        @DecimalMin(value = "0.0", message = "Le prix doit être supérieur ou égal à 0")
        @DecimalMax(value = "99999999.99", message = "Le prix ne doit pas dépasser 99999999.99")
        BigDecimal price,

        @Schema(description = "Quantité en stock (0 si absente)", example = "30", defaultValue = "0")
        @Min(value = 0, message = "La quantité ne peut pas être négative")
        Integer quantity
) {
}
