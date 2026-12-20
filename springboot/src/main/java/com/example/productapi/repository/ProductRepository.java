// Accès aux données de la table "products" via Spring Data JPA
package com.example.productapi.repository;

import com.example.productapi.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repository des produits : les opérations CRUD viennent de {@link JpaRepository}.
 */
public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * Produits dont le nom contient le texte donné (insensible à la casse), triés par id croissant.
     */
    List<Product> findByNameContainingIgnoreCaseOrderByIdAsc(String name);
}
