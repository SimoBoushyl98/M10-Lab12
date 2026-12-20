// Point d'entrée de l'API produits Spring Boot (Lab 11)
package com.example.productapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Classe de démarrage de l'application Spring Boot.
 */
@SpringBootApplication
public class ProductApiApplication {

    /**
     * Lance le serveur embarqué (port 8080 par défaut).
     */
    public static void main(String[] args) {
        SpringApplication.run(ProductApiApplication.class, args);
    }
}
