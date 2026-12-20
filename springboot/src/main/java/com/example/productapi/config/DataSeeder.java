// Insertion des 4 produits de démonstration du Lab 2 au démarrage (désactivable avec APP_SEED=false)
package com.example.productapi.config;

import com.example.productapi.model.Product;
import com.example.productapi.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Remplit la table au premier démarrage, uniquement si elle est vide, pour ne jamais dupliquer de données.
 */
@Component
@ConditionalOnProperty(name = "app.seed", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final ProductRepository productRepository;

    /**
     * Injection du repository par constructeur.
     */
    public DataSeeder(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Insère les produits de démonstration si la table {@code products} ne contient encore rien.
     */
    @Override
    public void run(String... args) {
        if (productRepository.count() > 0) {
            log.info("Table products déjà remplie : aucune donnée de démonstration insérée");
            return;
        }
        productRepository.saveAll(List.of(
                new Product("Laptop Dell XPS 13", "Ultrabook 13 pouces", new BigDecimal("12990.00"), 15),
                new Product("Souris Logitech MX Master", "Souris sans fil", new BigDecimal("899.00"), 40),
                new Product("Clavier mécanique Keychron", "Clavier switches brown", new BigDecimal("1250.00"), 25),
                new Product("Écran Samsung 27 pouces", "Écran 4K", new BigDecimal("3490.00"), 10)
        ));
        log.info("4 produits de démonstration insérés");
    }
}
