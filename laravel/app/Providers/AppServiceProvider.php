<?php

namespace App\Providers;

use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    /**
     * Register any application services.
     */
    public function register(): void
    {
        //
    }

    /**
     * Pas d'enveloppe `data` autour des resources : la liste est un tableau JSON brut,
     * exactement comme les réponses des API Spring Boot et Express du banc d'essai.
     */
    public function boot(): void
    {
        JsonResource::withoutWrapping();
    }
}
