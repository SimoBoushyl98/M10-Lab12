// Exception métier levée quand aucun produit ne correspond à l'id demandé (traduite en 404)
package com.example.productapi.exception;

/**
 * Produit introuvable ; interceptée par {@link GlobalExceptionHandler}.
 */
public class ProductNotFoundException extends RuntimeException {

    /**
     * Construit le message français renvoyé au client.
     */
    public ProductNotFoundException(Long id) {
        super("Produit introuvable avec l'id " + id);
    }
}
