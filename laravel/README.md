# API produits – Laravel (LAB 12)

Projet Laravel 13 minimal créé pour le banc d'essai (`composer create-project laravel/laravel`) :
il n'expose que `/api/products`, avec le même contrat JSON que les API Spring Boot et Express
(tableau brut, `price` en nombre, mêmes codes HTTP). Voir le [README du LAB 12](../README.md).

| Fichier | Rôle |
|---|---|
| `app/Models/Product.php` | modèle de la table commune `products` (prix casté en `float`) |
| `app/Http/Controllers/Api/ProductController.php` | index (tri par id, filtre `?name=`), store (201 + `Location`), show, update (PUT complet), destroy (204) |
| `app/Http/Requests/ProductRequest.php` | `name` obligatoire, `price` ≥ 0, `quantity` entier ≥ 0 facultatif |
| `app/Http/Resources/ProductResource.php` | 5 champs ; `JsonResource::withoutWrapping()` dans `AppServiceProvider` (pas d'enveloppe `data`) |
| `bootstrap/app.php` | routes API et 404 JSON `{"status": 404, "message": "Produit introuvable"}` |
| `Dockerfile`, `docker/` | php-fpm + nginx sur le port 8000, opcache, pool php-fpm de 10 processus, caches de config/routes au démarrage |

```bash
composer install && php artisan test      # 6 tests (SQLite en mémoire)
```

Dans Docker, la table est créée par `mysql/01-schema.sql` : les migrations ne tournent pas et
sessions/cache sont en mémoire (`SESSION_DRIVER=array`, `CACHE_STORE=array`).
