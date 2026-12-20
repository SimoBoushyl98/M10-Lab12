// Contrôleur REST des produits, documenté avec les annotations OpenAPI (springdoc)
package com.example.productapi.controller;

import com.example.productapi.config.OpenApiConfig;
import com.example.productapi.dto.ErrorResponse;
import com.example.productapi.dto.PriceUpdateRequest;
import com.example.productapi.dto.ProductRequest;
import com.example.productapi.dto.ProductResponse;
import com.example.productapi.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * Endpoints CRUD sous {@code /api/products}. Les opérations d'écriture exigent la clé API
 * quand elle est configurée (voir {@code ApiKeyInterceptor}).
 */
@RestController
@RequestMapping("/api/products")
@Tag(name = "Produits", description = "Gestion du catalogue de produits (CRUD)")
public class ProductController {

    private final ProductService productService;

    /**
     * Injection du service par constructeur.
     */
    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Liste les produits, avec un filtre facultatif sur le nom.
     */
    @GetMapping
    @Operation(summary = "Lister les produits",
            description = "Retourne tous les produits triés par id croissant. "
                    + "Le paramètre facultatif `name` filtre les produits dont le nom contient ce texte (sans tenir compte de la casse).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des produits (éventuellement vide)")
    })
    public List<ProductResponse> getAll(
            @Parameter(description = "Texte recherché dans le nom", example = "laptop")
            @RequestParam(required = false) String name) {
        return productService.findAll(name);
    }

    /**
     * Ancienne route de recherche du Lab 2, conservée pour compatibilité.
     */
    @GetMapping("/search")
    @Operation(summary = "Rechercher par nom (route du Lab 2)",
            description = "Équivalent de `GET /api/products?name=...`, conservé pour compatibilité.",
            deprecated = true)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produits correspondants"),
            @ApiResponse(responseCode = "400", description = "Paramètre `name` manquant",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public List<ProductResponse> search(@RequestParam String name) {
        return productService.findAll(name);
    }

    /**
     * Retourne un produit par son id.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Récupérer un produit", description = "Retourne le produit correspondant à l'id.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produit trouvé"),
            @ApiResponse(responseCode = "400", description = "Id non numérique",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produit introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ProductResponse getById(@Parameter(description = "Id du produit", example = "1") @PathVariable Long id) {
        return productService.findById(id);
    }

    /**
     * Crée un produit et renvoie son URL dans l'en-tête {@code Location}.
     */
    @PostMapping
    @SecurityRequirement(name = OpenApiConfig.SECURITY_SCHEME)
    @Operation(summary = "Créer un produit",
            description = "Crée un produit. `name` et `price` sont obligatoires, `quantity` vaut 0 si absente. "
                    + "Renvoie 201 avec l'en-tête `Location`.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Produit créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Clé API manquante ou invalide",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    /**
     * Remplace entièrement un produit existant.
     */
    @PutMapping("/{id}")
    @SecurityRequirement(name = OpenApiConfig.SECURITY_SCHEME)
    @Operation(summary = "Modifier un produit",
            description = "Remplace tous les champs du produit (mêmes règles de validation que la création).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produit modifié"),
            @ApiResponse(responseCode = "400", description = "Données invalides",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Clé API manquante ou invalide",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produit introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ProductResponse update(@Parameter(description = "Id du produit", example = "1") @PathVariable Long id,
                                  @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    /**
     * Modifie uniquement le prix d'un produit (exercice 1).
     */
    @PatchMapping("/{id}/price")
    @SecurityRequirement(name = OpenApiConfig.SECURITY_SCHEME)
    @Operation(summary = "Modifier le prix d'un produit",
            description = "Met à jour uniquement le prix. Corps attendu : `{\"price\": 99.90}`.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Prix modifié, produit mis à jour renvoyé"),
            @ApiResponse(responseCode = "400", description = "Prix absent ou négatif",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Clé API manquante ou invalide",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produit introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ProductResponse updatePrice(@Parameter(description = "Id du produit", example = "1") @PathVariable Long id,
                                       @Valid @RequestBody PriceUpdateRequest request) {
        return productService.updatePrice(id, request.price());
    }

    /**
     * Supprime un produit.
     */
    @DeleteMapping("/{id}")
    @SecurityRequirement(name = OpenApiConfig.SECURITY_SCHEME)
    @Operation(summary = "Supprimer un produit", description = "Supprime définitivement le produit.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Produit supprimé"),
            @ApiResponse(responseCode = "401", description = "Clé API manquante ou invalide",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produit introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(@Parameter(description = "Id du produit", example = "1") @PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
