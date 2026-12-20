# Product API – Express (LAB 11)

> **LAB 12** : copie de `LAB-11/product-api-express`, sans modification du code. Dans le banc d'essai, elle lit la table commune
> `products_db.products` créée par `mysql/01-schema.sql` (`DB_AUTO_MIGRATE=false`, `APP_SEED=false`, sans `API_KEY`).
> Voir le [README du LAB 12](../README.md). Le reste de ce fichier décrit l'API telle qu'au LAB 11.

API REST de gestion de produits écrite avec **Express 5** et **MySQL** (`mysql2/promise`), documentée en **OpenAPI 3.0** (Swagger UI), testée avec **Mocha + Supertest** et **Postman/Newman**, et conteneurisée avec **Docker**.

Elle respecte le même contrat que l'API Spring Boot du LAB 11 (même table `products`, mêmes routes, mêmes codes HTTP).

## Prérequis

- Node.js 20 (testé avec 20.20) et npm 10
- MySQL 8 (local ou conteneur) pour lancer l'API ; **inutile pour les tests Mocha**
- Docker (pour l'image et la vérification en conteneur)

## Installation

```bash
cd product-api-express
npm install
cp .env.example .env   # puis adapter les valeurs
```

## Variables d'environnement

| Variable | Défaut | Rôle |
|---|---|---|
| `PORT` | `3000` | Port HTTP de l'API |
| `DB_HOST` | `localhost` | Hôte MySQL |
| `DB_PORT` | `3306` | Port MySQL |
| `DB_USER` | `root` | Utilisateur MySQL |
| `DB_PASSWORD` | *(vide)* | Mot de passe MySQL |
| `DB_NAME` | `productdb` | Base de données |
| `API_KEY` | *(vide)* | Clé exigée sur les écritures ; vide = pas de contrôle |
| `DB_AUTO_MIGRATE` | `true` | `false` = ne pas exécuter `CREATE TABLE IF NOT EXISTS` au démarrage |
| `APP_SEED` | `true` | `false` = ne pas insérer les 4 produits de démonstration (insérés seulement si la table est vide) |
| `DB_POOL_SIZE` | `10` | Taille du pool de connexions mysql2 |
| `DB_CONNECT_RETRIES` | `15` | Nombre de tentatives de connexion à MySQL au démarrage |
| `DB_CONNECT_DELAY_MS` | `2000` | Pause entre deux tentatives (ms) |

Au démarrage, l'API attend MySQL (utile dans `docker compose`, où la base peut démarrer plus lentement), crée la table si besoin puis insère les produits de démonstration. Si MySQL reste injoignable après toutes les tentatives, le processus s'arrête avec le code 1.

Table créée :

```sql
CREATE TABLE IF NOT EXISTS products (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  description TEXT NULL,
  price DECIMAL(10,2) NOT NULL,
  quantity INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

## Lancement local

```bash
npm run dev     # node --watch : redémarre à chaque modification, charge .env s'il existe
npm start       # node src/index.js : les variables doivent être exportées dans le shell
```

## Endpoints

| Méthode | URL | Clé API | Réponses |
|---|---|---|---|
| GET | `/api/products` | non | 200 (tableau trié par id) ; filtre `?name=` (contient, insensible à la casse) |
| GET | `/api/products/{id}` | non | 200, 404 |
| POST | `/api/products` | oui | 201 + en-tête `Location: /api/products/{id}`, 400, 401 |
| PUT | `/api/products/{id}` | oui | 200 (remplacement complet), 400, 401, 404 |
| DELETE | `/api/products/{id}` | oui | 204, 401, 404 |
| GET | `/health` | non | 200 `{"status":"UP"}` (HEALTHCHECK Docker) |
| GET | `/api-docs` | non | Swagger UI |
| GET | `/api-docs.json` | non | Spécification OpenAPI brute (JSON) |

Produit renvoyé : `{"id":1,"name":"...","description":null,"price":79.99,"quantity":0}` — `id` et `price` sont des nombres JSON (mysql2 renvoie `DECIMAL` sous forme de chaîne, l'API le convertit), les horodatages ne sont pas exposés.

Règles de validation (POST et PUT) :

- `name` : chaîne obligatoire, non vide, 255 caractères maximum (espaces de début et de fin supprimés) ;
- `description` : facultative, chaîne ou `null` ;
- `price` : nombre JSON obligatoire, ≥ 0 (une chaîne `"79.99"` est refusée), arrondi à 2 décimales ;
- `quantity` : entier facultatif, ≥ 0, `0` par défaut.

Format des erreurs (toujours en JSON, messages en français) :

```json
{ "status": 400, "message": "Données du produit invalides",
  "errors": { "name": "Le nom est obligatoire", "price": "Le prix doit être supérieur ou égal à 0" } }
```

- JSON mal formé → 400 `{"status":400,"message":"Corps de requête invalide : JSON mal formé"}` ;
- id non numérique (`/api/products/abc`) → **404** : un tel id ne peut désigner aucun produit ;
- route inconnue → 404 JSON ; erreur inattendue (ex. MySQL indisponible) → 500 `{"status":500,"message":"Erreur interne du serveur"}`, sans trace de pile (l'erreur est journalisée côté serveur).

## Documentation Swagger / OpenAPI

- Swagger UI : <http://localhost:3000/api-docs> en local, <http://localhost:8082/api-docs> avec docker compose
- Spécification brute : `/api-docs.json`
- Fichier source : [`docs/express-openapi.yaml`](docs/express-openapi.yaml) (copie dans `../docs/openapi/express-openapi.yaml`)

**Pourquoi charger le YAML directement plutôt que swagger-jsdoc ?** L'étape 7 de l'énoncé cite `swagger-jsdoc`, qui reconstruit la spécification à partir de commentaires `@openapi` dispersés dans les routes. Ici la spécification est écrite à la main dans un seul fichier YAML (approche *design-first*), puis chargée avec `js-yaml` et servie par `swagger-ui-express` comme à l'étape 9 :

- le même fichier sert de contrat commun avec l'API Spring et est copié tel quel dans `docs/openapi/` ;
- il peut être importé directement dans Postman ou validé par un linter, sans démarrer l'application ;
- le code des routes reste lisible, sans longs blocs de commentaires YAML ;
- une dépendance de moins (`swagger-jsdoc`).

En contrepartie, le fichier doit être mis à jour à la main quand une route change ; le test Mocha `GET /api-docs.json` vérifie au moins qu'il est bien chargé et servi.

## Sécurité par clé API (exercice 2)

Si `API_KEY` est définie, toute requête `POST`, `PUT`, `PATCH` ou `DELETE` sous `/api` doit contenir :

```
Authorization: Bearer <API_KEY>
```

Sinon l'API répond `401 {"status":401,"message":"Clé API manquante ou invalide"}` avec l'en-tête `WWW-Authenticate: Bearer`. Les `GET` restent publics. La comparaison utilise `crypto.timingSafeEqual` (temps constant, après vérification de la longueur) pour ne pas laisser deviner la clé caractère par caractère. Si `API_KEY` est vide, aucun contrôle n'est fait (un avertissement est affiché au démarrage).

Dans Swagger UI, cliquer sur **Authorize** et saisir la clé (sans le préfixe `Bearer`).

## Tests automatisés (Mocha + Supertest)

```bash
npm test
```

Les tests (`test/products.test.js`) appellent `createApp()` avec un **dépôt en mémoire** (`MemoryProductRepository`) : aucune base MySQL n'est nécessaire. Ils couvrent la liste (« tableau non vide »), le filtre par nom, 404, la création (201 + `Location`), les cas de validation 400 (nom manquant ou vide, prix négatif ou en chaîne, quantité non entière, JSON mal formé), PUT 200/400/404, DELETE 204/404, la clé API (401 sans clé ou avec une mauvaise clé, succès avec la clé, API ouverte si la clé est vide), `/health`, `/api-docs.json`, Swagger UI, la route inconnue et l'erreur 500.

## Tests Postman / Newman

Fichiers (dossier `LAB-11/postman/`) :

- `Product-API-Express.postman_collection.json` : 8 requêtes dans un ordre réexécutable (liste, création, lecture, modification, création sans clé → 401, corps invalide → 400, suppression → 204, lecture du produit supprimé → 404). La collection supprime le produit qu'elle crée.
- `express-dev.postman_environment.json` : `baseUrl = http://localhost:8082`, `API_KEY = lab11-secret-key`.

Depuis le dossier `LAB-11` :

```bash
npx -y newman@6 run postman/Product-API-Express.postman_collection.json \
  -e postman/express-dev.postman_environment.json
# autre URL : ajouter --env-var baseUrl=http://localhost:3000
```

L'API doit avoir été démarrée avec `API_KEY=lab11-secret-key`, sinon le test « 401 » échoue (et crée un produit).

## Docker

```bash
# Construction de l'image (étape 17)
docker build -t lab11/product-api-express:latest .

# Exécution (MySQL accessible sous le nom "mysql" sur le réseau Docker "lab11-net")
docker run -d --name product-api-express --network lab11-net -p 8082:3000 \
  -e DB_HOST=mysql -e DB_USER=root -e DB_PASSWORD=root -e DB_NAME=productdb \
  -e API_KEY=lab11-secret-key \
  lab11/product-api-express:latest

docker ps   # la colonne STATUS passe à "(healthy)" quand /health répond
```

Caractéristiques de l'image :

- multi-étapes sur `node:20-alpine` : l'étape `deps` exécute `npm ci --omit=dev`, l'étape finale ne copie que `node_modules`, `src`, `docs` et `package.json` (≈ 157 Mo, dont l'essentiel est l'image Node elle-même) ;
- `NODE_ENV=production`, exécution par l'utilisateur non-root `node`, `EXPOSE 3000` ;
- `HEALTHCHECK` : `wget -qO- http://localhost:3000/health` ;
- `CMD ["node","src/index.js"]` : Node reçoit directement `SIGTERM`, l'API termine les requêtes en cours et ferme le pool MySQL (`docker stop` immédiat) ;
- `.dockerignore` exclut `node_modules`, `test`, `.env`, etc.

## Structure

```
product-api-express/
├── src/
│   ├── index.js                          # démarrage : config, attente MySQL, schéma, seed, serveur
│   ├── app.js                            # createApp({ repository, apiKey }) : sans accès base
│   ├── routes/products.js                # routes CRUD /api/products
│   ├── middleware/apiKey.js              # contrôle Authorization: Bearer
│   ├── middleware/errorHandler.js        # 404 JSON + format d'erreur commun
│   ├── validation/productValidator.js    # règles de validation
│   ├── repositories/mysqlProductRepository.js
│   ├── repositories/memoryProductRepository.js
│   └── db/schema.js                      # CREATE TABLE + produits de démonstration
├── docs/express-openapi.yaml             # spécification OpenAPI 3.0
├── test/products.test.js                 # tests Mocha + Supertest
├── Dockerfile, .dockerignore, .env.example, .mocharc.json
└── package.json
```

## Écarts par rapport à l'énoncé

- **Pas de `npm run build`** dans le Dockerfile : le projet est en JavaScript exécuté directement par Node (ni TypeScript ni bundler), il n'y a rien à compiler.
- **Pas de `swagger-jsdoc`** : spécification OpenAPI écrite à la main en YAML et chargée avec `js-yaml` (voir la section Swagger).
- **Id non numérique → 404** (et non 400).
- **Bornes supplémentaires** : `price` ≤ 99 999 999,99 et `quantity` ≤ 2 147 483 647 (limites de `DECIMAL(10,2)` et `INT`), pour renvoyer un 400 clair plutôt qu'une erreur MySQL 500.
- **Variables en plus** : `DB_POOL_SIZE`, `DB_CONNECT_RETRIES` et `DB_CONNECT_DELAY_MS` (valeurs par défaut adaptées à docker compose).
- `/health` indique que le processus HTTP répond ; il n'interroge pas MySQL (une base indisponible donne des 500 sur `/api/products`, pas un conteneur « unhealthy »).
