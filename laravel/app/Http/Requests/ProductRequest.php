<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

/**
 * Valide le corps de POST et PUT /api/products (mêmes règles que Spring et Express).
 */
class ProductRequest extends FormRequest
{
    /**
     * API publique : pas d'authentification dans le banc d'essai.
     */
    public function authorize(): bool
    {
        return true;
    }

    /**
     * name obligatoire, price ≥ 0 obligatoire, quantity entier ≥ 0 facultatif (0 par défaut).
     *
     * @return array<string, string>
     */
    public function rules(): array
    {
        return [
            'name' => 'required|string|max:255',
            'description' => 'nullable|string',
            'price' => 'required|numeric|min:0|max:99999999.99',
            'quantity' => 'sometimes|integer|min:0',
        ];
    }
}
