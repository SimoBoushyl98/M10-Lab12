<?php

namespace App\Models;

use Database\Factories\ProductFactory;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;

/**
 * Produit de la table `products` partagée avec les API Spring Boot et Express (LAB 12).
 */
class Product extends Model
{
    /** @use HasFactory<ProductFactory> */
    use HasFactory;

    /**
     * Attributs autorisés à l'affectation de masse.
     *
     * @var list<string>
     */
    protected $fillable = ['name', 'description', 'price', 'quantity'];

    /**
     * price en nombre JSON (comme Spring et Express) et non en chaîne décimale.
     *
     * @return array<string, string>
     */
    protected function casts(): array
    {
        return [
            'price' => 'float',
            'quantity' => 'integer',
        ];
    }
}
