<?php

/*
 * Routes du banc d'essai : /api/products (préfixe /api ajouté par bootstrap/app.php).
 */

use App\Http\Controllers\Api\ProductController;
use Illuminate\Support\Facades\Route;

// PUT complet comme Spring et Express (PATCH reste accepté par apiResource)
Route::apiResource('products', ProductController::class);
