// DTO d'entrée de PATCH /api/products/{id}/price (exercice 1 du Lab 11)
package com.example.productapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Corps JSON contenant uniquement le nouveau prix.
 */
@Schema(description = "Nouveau prix d'un produit")
public record PriceUpdateRequest(

        @Schema(description = "Nouveau prix, supérieur ou égal à 0", example = "99.90")
        @NotNull(message = "Le prix est obligatoire")
        @DecimalMin(value = "0.0", message = "Le prix doit être supérieur ou égal à 0")
        @DecimalMax(value = "99999999.99", message = "Le prix ne doit pas dépasser 99999999.99")
        BigDecimal price
) {
}
