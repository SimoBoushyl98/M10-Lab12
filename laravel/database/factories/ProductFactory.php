<?php

namespace Database\Factories;

use App\Models\Product;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * Génère des produits factices pour les tests.
 *
 * @extends Factory<Product>
 */
class ProductFactory extends Factory
{
    /**
     * Produit avec un prix à 2 décimales et un stock aléatoire.
     *
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'name' => ucfirst(fake()->words(2, true)),
            'description' => fake()->sentence(),
            'price' => fake()->randomFloat(2, 1, 500),
            'quantity' => fake()->numberBetween(0, 100),
        ];
    }
}
