<?php

namespace Tests\Feature\Api;

use App\Models\Product;
use Illuminate\Foundation\Testing\LazilyRefreshDatabase;
use Tests\TestCase;

/**
 * Contrat HTTP de /api/products, identique pour les trois API du LAB 12.
 */
class ProductApiTest extends TestCase
{
    use LazilyRefreshDatabase;

    public function test_lists_all_products_as_a_plain_json_array_ordered_by_id(): void
    {
        $first = Product::factory()->create(['price' => 10.99]);
        Product::factory()->create();

        $this->getJson('/api/products')
            ->assertOk()
            ->assertJsonCount(2)
            ->assertJsonPath('0.id', $first->id)
            ->assertJsonPath('0.price', 10.99)
            ->assertJsonStructure(['*' => ['id', 'name', 'description', 'price', 'quantity']]);
    }

    public function test_filters_by_name(): void
    {
        Product::factory()->create(['name' => 'Produit A']);
        Product::factory()->create(['name' => 'Autre']);

        $this->getJson('/api/products?name=produit')->assertOk()->assertJsonCount(1);
    }

    public function test_creates_a_product_and_returns_201_with_location(): void
    {
        $response = $this->postJson('/api/products', ['name' => 'Test Prod', 'price' => 12.34]);

        $response->assertCreated()
            ->assertJsonPath('name', 'Test Prod')
            ->assertJsonPath('price', 12.34)
            ->assertJsonPath('quantity', 0)
            ->assertHeader('Location', '/api/products/'.$response->json('id'));
    }

    public function test_rejects_missing_name_and_negative_price_with_422(): void
    {
        $this->postJson('/api/products', ['price' => -1])
            ->assertUnprocessable()
            ->assertJsonValidationErrors(['name', 'price']);
    }

    public function test_put_replaces_the_product(): void
    {
        $product = Product::factory()->create(['quantity' => 50]);

        $this->putJson('/api/products/'.$product->id, ['name' => 'Bulk Prod', 'price' => 9.99])
            ->assertOk()
            ->assertJsonPath('name', 'Bulk Prod')
            ->assertJsonPath('quantity', 0);
    }

    public function test_delete_returns_204_then_404(): void
    {
        $product = Product::factory()->create();

        $this->deleteJson('/api/products/'.$product->id)->assertNoContent();
        $this->getJson('/api/products/'.$product->id)
            ->assertNotFound()
            ->assertExactJson(['status' => 404, 'message' => 'Produit introuvable']);
    }
}
