<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Requests\ProductRequest;
use App\Http\Resources\ProductResource;
use App\Models\Product;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

/**
 * CRUD des produits du banc d'essai (LAB 12), même contrat que les API Spring Boot et Express.
 */
class ProductController extends Controller
{
    /**
     * GET /api/products — tous les produits par id croissant ; ?name= filtre sur le nom.
     */
    public function index(Request $request): JsonResponse
    {
        $products = Product::query()
            ->when($request->query('name'), fn ($query, $name) => $query->where('name', 'like', "%{$name}%"))
            ->orderBy('id')
            ->get();

        return ProductResource::collection($products)->response();
    }

    /**
     * POST /api/products — 201 avec le produit créé et l'en-tête Location.
     */
    public function store(ProductRequest $request): JsonResponse
    {
        $product = Product::create(['quantity' => 0, ...$request->validated()]);

        return (new ProductResource($product))
            ->response()
            ->setStatusCode(Response::HTTP_CREATED)
            ->header('Location', '/api/products/'.$product->id);
    }

    /**
     * GET /api/products/{product} — 404 JSON si l'id n'existe pas.
     */
    public function show(Product $product): JsonResponse
    {
        return (new ProductResource($product))->response();
    }

    /**
     * PUT /api/products/{product} — remplacement complet (mêmes règles qu'à la création).
     */
    public function update(ProductRequest $request, Product $product): JsonResponse
    {
        $product->update(['quantity' => 0, ...$request->validated()]);

        return (new ProductResource($product))->response();
    }

    /**
     * DELETE /api/products/{product} — 204 sans corps.
     */
    public function destroy(Product $product): Response
    {
        $product->delete();

        return response()->noContent();
    }
}
