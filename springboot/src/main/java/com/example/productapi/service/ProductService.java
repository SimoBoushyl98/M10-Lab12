// Logique métier des produits : lecture, création, modification et suppression en base
package com.example.productapi.service;

import com.example.productapi.dto.ProductRequest;
import com.example.productapi.dto.ProductResponse;
import com.example.productapi.exception.ProductNotFoundException;
import com.example.productapi.model.Product;
import com.example.productapi.repository.ProductRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Service des produits : fait le lien entre le contrôleur (DTO) et le repository (entités).
 */
@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    /**
     * Injection du repository par constructeur.
     */
    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Liste les produits triés par id ; si {@code name} est renseigné, filtre sur le nom (contient, sans casse).
     */
    public List<ProductResponse> findAll(String name) {
        List<Product> products = (name == null || name.isBlank())
                ? productRepository.findAll(Sort.by("id"))
                : productRepository.findByNameContainingIgnoreCaseOrderByIdAsc(name.trim());
        return products.stream()
                .map(ProductResponse::from)
                .toList();
    }

    /**
     * Retourne un produit ou lève {@link ProductNotFoundException}.
     */
    public ProductResponse findById(Long id) {
        return ProductResponse.from(getOrThrow(id));
    }

    /**
     * Crée un produit ; la quantité vaut 0 si elle n'est pas fournie.
     */
    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product(request.name(), request.description(),
                toMoney(request.price()), quantityOrZero(request.quantity()));
        return ProductResponse.from(productRepository.save(product));
    }

    /**
     * Remplace tous les champs d'un produit existant (sémantique PUT).
     */
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getOrThrow(id);
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(toMoney(request.price()));
        product.setQuantity(quantityOrZero(request.quantity()));
        return ProductResponse.from(product);
    }

    /**
     * Modifie uniquement le prix d'un produit (exercice 1 : PATCH /price).
     */
    @Transactional
    public ProductResponse updatePrice(Long id, BigDecimal price) {
        Product product = getOrThrow(id);
        product.setPrice(toMoney(price));
        return ProductResponse.from(product);
    }

    /**
     * Supprime un produit ou lève {@link ProductNotFoundException} s'il n'existe pas.
     */
    @Transactional
    public void delete(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }
        productRepository.deleteById(id);
    }

    private Product getOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    // Arrondi à 2 décimales comme la colonne DECIMAL(10,2), pour que la réponse corresponde à ce qui est stocké
    private BigDecimal toMoney(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    private Integer quantityOrZero(Integer quantity) {
        return quantity == null ? 0 : quantity;
    }
}
