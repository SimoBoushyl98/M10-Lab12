# Lab 11 – API REST Produits (Spring Boot) : OpenAPI, tests et Docker

> **LAB 12** : copie de `LAB-11/product-api-spring`, sans modification du code. Dans le banc d'essai, elle lit la table commune
> `products_db.products` créée par `mysql/01-schema.sql` (`SPRING_JPA_HIBERNATE_DDL_AUTO=none`, `APP_SEED=false`, sans `API_KEY`).
> Voir le [README du LAB 12](../README.md). Le reste de ce fichier décrit l'API telle qu'au LAB 11.

Reprise de l'API produits du Lab 2, passée sur une vraie base MySQL (Spring Data JPA), documentée avec
OpenAPI / Swagger UI (springdoc), testée avec JUnit 5 + MockMvc et Postman / Newman, puis conteneurisée
avec un Dockerfile multi-étapes.

Exercices du lab réalisés :

1. **Exercice 1** : `PATCH /api/products/{id}/price` pour modifier uniquement le prix.
2. **Exercice 2** : protection des opérations d'écriture par clé API (`Authorization: Bearer <API_KEY>`).

## Prérequis

- **Docker** (utilisé pour MySQL, pour l'image de l'API et pour lancer Maven sans l'installer)
- **JDK 21** uniquement si l'on veut utiliser `./mvnw` directement sur la machine
- **Node.js 18+** pour lancer la collection Postman avec Newman (`npx`)
- Postman (facultatif, pour exécuter la collection à la main)

> Sur le poste de développement, Maven n'est pas installé et le JDK local est en version 20 :
> le projet étant en Java 21, toutes les commandes Maven ci-dessous passent par l'image
> `maven:3.9-eclipse-temurin-21`.

## Structure

```
product-api-spring/
├── Dockerfile, .dockerignore
├── mvnw, mvnw.cmd, .mvn/           wrapper Maven (utilisé par le Dockerfile)
├── pom.xml
└── src
    ├── main/java/com/example/productapi
    │   ├── controller/   ProductController (annotations OpenAPI)
    │   ├── service/      ProductService
    │   ├── repository/   ProductRepository (Spring Data JPA)
    │   ├── model/        Product (entité JPA, table products)
    │   ├── dto/          ProductRequest, PriceUpdateRequest, ProductResponse, ErrorResponse
    │   ├── exception/    ProductNotFoundException, GlobalExceptionHandler
    │   ├── security/     ApiKeyInterceptor (exercice 2)
    │   └── config/       OpenApiConfig, WebConfig, DataSeeder
    ├── main/resources/application.properties
    └── test/             ProductControllerTest, ApiKeySecurityTest, ApiInfrastructureTest
                          + application-test.properties (H2)
```

Fichiers associés à la racine de `LAB-11/` :

- `postman/Product-API-Spring.postman_collection.json` et `postman/spring-dev.postman_environment.json`
- `docs/openapi/spring-openapi.yaml` (spécification exportée)

## Lancement local

### 1. Démarrer MySQL

```bash
docker run -d --name lab11-mysql -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=productdb mysql:8.0
```

Si le port 3306 est déjà pris, mapper un autre port (ex. `-p 3307:3306`) et adapter `SPRING_DATASOURCE_URL`.

### 2a. Avec le wrapper Maven (JDK 21 installé)

```bash
./mvnw spring-boot:run
# avec une clé API et un autre port MySQL :
API_KEY=lab11-secret-key \
SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3307/productdb?useSSL=false&allowPublicKeyRetrieval=true' \
./mvnw spring-boot:run
```

### 2b. Sans Maven ni JDK 21 : Maven dans Docker

```bash
# tests
docker run --rm -v "$PWD":/app -v "$HOME/.m2":/root/.m2 -w /app maven:3.9-eclipse-temurin-21 mvn -B test
# construction du jar (target/product-api-spring.jar)
docker run --rm -v "$PWD":/app -v "$HOME/.m2":/root/.m2 -w /app maven:3.9-eclipse-temurin-21 mvn -B package -DskipTests
```

Le volume `$HOME/.m2` garde les dépendances téléchargées entre deux exécutions.

L'API écoute sur `http://localhost:8080`. Au premier démarrage, les 4 produits de démonstration du Lab 2
sont insérés si la table est vide.

## Variables d'environnement

| Variable | Valeur par défaut | Rôle |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/productdb?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true` | URL JDBC MySQL |
| `SPRING_DATASOURCE_USERNAME` | `root` | Utilisateur MySQL |
| `SPRING_DATASOURCE_PASSWORD` | `root` | Mot de passe MySQL |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | `update` | `update` : Hibernate crée la table ; `none` : table créée par un `init.sql` |
| `APP_SEED` | `true` | Insère les 4 produits de démo si la table est vide (`false` pour désactiver) |
| `API_KEY` | *(vide)* | Clé exigée en écriture ; vide = aucun contrôle |
| `JAVA_TOOL_OPTIONS` | *(vide)* | Options JVM facultatives (ex. `-Xmx256m`) |

## Table `products`

L'entité JPA correspond exactement au schéma commun aux API Spring, Express et Laravel, ce qui permet
de démarrer avec `SPRING_JPA_HIBERNATE_DDL_AUTO=none` sur une table créée par script :

```sql
CREATE TABLE products (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(255)  NOT NULL,
  description TEXT          NULL,
  price       DECIMAL(10,2) NOT NULL,
  quantity    INT           NOT NULL DEFAULT 0,
  created_at  TIMESTAMP     NULL,
  updated_at  TIMESTAMP     NULL
);
```

## Endpoints

| Méthode | URL | Clé API | Succès | Erreurs |
|---|---|---|---|---|
| GET | `/api/products` (option `?name=...`) | non | 200 | – |
| GET | `/api/products/{id}` | non | 200 | 400, 404 |
| POST | `/api/products` | **oui** | 201 + `Location` | 400, 401 |
| PUT | `/api/products/{id}` | **oui** | 200 | 400, 401, 404 |
| PATCH | `/api/products/{id}/price` | **oui** | 200 | 400, 401, 404 |
| DELETE | `/api/products/{id}` | **oui** | 204 | 401, 404 |
| GET | `/api/products/search?name=...` | non | 200 | 400 (route du Lab 2, dépréciée) |
| GET | `/actuator/health` | non | 200 `{"status":"UP"}` | statut `DOWN` si un indicateur (dont la base) échoue |

- La liste est triée par id croissant ; `?name=` filtre les noms qui **contiennent** le texte, sans tenir compte de la casse.
- Règles de validation (POST et PUT) : `name` obligatoire, non vide, 255 caractères max ; `description` facultative ;
  `price` obligatoire, ≥ 0 ; `quantity` facultative, entier ≥ 0 (0 par défaut).
- PUT remplace **tous** les champs : un champ facultatif absent du corps est remis à `null` (description) ou à 0 (quantité).

Produit renvoyé (le prix est un nombre JSON, les dates ne sont pas exposées) :

```json
{"id": 1, "name": "Laptop Dell XPS 13", "description": "Ultrabook 13 pouces", "price": 12990.0, "quantity": 15}
```

Erreurs (toujours `status` + `message`, et `errors` pour la validation) :

```json
{"status": 400, "message": "Données invalides", "errors": {"name": "Le nom est obligatoire", "price": "Le prix doit être supérieur ou égal à 0"}}
{"status": 401, "message": "Clé API manquante ou invalide"}
{"status": 404, "message": "Produit introuvable avec l'id 42"}
```

## Documentation OpenAPI

| Ressource | URL (lancement local) |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html (redirige vers `/swagger-ui/index.html`) |
| Spécification JSON | http://localhost:8080/v3/api-docs |
| Spécification YAML | http://localhost:8080/v3/api-docs.yaml |

- Les métadonnées (titre « Product API – Spring Boot », version 1.0) et le schéma de sécurité sont déclarés dans `OpenApiConfig`.
- Le contrôleur utilise `@Tag`, `@Operation`, `@ApiResponses` et `@SecurityRequirement` ; les DTO portent des `@Schema` avec exemples.
- La spécification exportée se trouve dans `../docs/openapi/spring-openapi.yaml`. Pour la régénérer depuis
  l'API lancée (ici publiée sur le port 8081) :

```bash
curl -s http://localhost:8081/v3/api-docs.yaml -o ../docs/openapi/spring-openapi.yaml
```

## Sécurité par clé API (exercice 2)

Si `API_KEY` est définie, les requêtes **POST, PUT, PATCH et DELETE** sur `/api/**` doivent contenir
l'en-tête `Authorization: Bearer <API_KEY>`. Sinon l'API répond **401** avec
`{"status":401,"message":"Clé API manquante ou invalide"}` et l'en-tête `WWW-Authenticate: Bearer`.
Les GET, Swagger UI et l'actuator restent publics. Si `API_KEY` est vide, aucun contrôle n'est fait
(utile pour le lab de tests de charge).

Le contrôle est fait par `ApiKeyInterceptor` (un `HandlerInterceptor` Spring MVC branché sur `/api/**`).
Dans Swagger UI, cliquer sur **Authorize** et coller la clé (sans le mot `Bearer`) pour tester les écritures.

```bash
curl -i -X POST http://localhost:8080/api/products \
  -H 'Authorization: Bearer lab11-secret-key' -H 'Content-Type: application/json' \
  -d '{"name": "Casque Sony WH-1000XM5", "price": 79.99, "quantity": 30}'
```

## Tests JUnit (étape 15)

Tests d'intégration `@SpringBootTest` + `@AutoConfigureMockMvc`, profil `test` : base **H2 en mémoire
(mode MySQL)**, pas de données de démo, clé API `test-api-key`. Chaque test est annoté `@Transactional`,
donc ses données sont annulées (rollback) à la fin.

| Classe | Tests | Contenu |
|---|---|---|
| `ProductControllerTest` | 16 | liste (`jsonPath("$[0].id").exists()`, tri), filtre par nom, GET 200/404/400, POST 201 + `Location`, valeurs par défaut, validation 400 avec `errors`, PUT 200/404, DELETE 204/404, PATCH prix 200/400/404 |
| `ApiKeySecurityTest` | 4 | 401 sans clé, 401 avec une mauvaise clé (rien n'est supprimé), GET public, clé vide = pas de contrôle |
| `ApiInfrastructureTest` | 2 | `/actuator/health` = UP, `/v3/api-docs` contient le titre et la sécurité sur les écritures |

```bash
docker run --rm -v "$PWD":/app -v "$HOME/.m2":/root/.m2 -w /app maven:3.9-eclipse-temurin-21 mvn -B test
# ou, avec un JDK 21 : ./mvnw test
```

Résultat attendu : `Tests run: 22, Failures: 0, Errors: 0, Skipped: 0`.

## Tests Postman / Newman (étapes 12 à 14)

- Collection : `../postman/Product-API-Spring.postman_collection.json`
- Environnement : `../postman/spring-dev.postman_environment.json` (`baseUrl` = `http://localhost:8081`, `API_KEY` = `lab11-secret-key`)

Ordre des requêtes : lister (200, tableau non vide) → créer (201, id mémorisé) → lire → PUT → PATCH prix →
créer sans clé (401) → corps invalide (400) → supprimer (204) → relire (404). Le produit créé est supprimé
à la fin, la collection peut donc être relancée autant de fois que voulu.

```bash
cd ..   # dossier LAB-11
npx -y newman@6 run postman/Product-API-Spring.postman_collection.json \
  -e postman/spring-dev.postman_environment.json
# pour viser un autre port sans modifier l'environnement :
npx -y newman@6 run postman/Product-API-Spring.postman_collection.json \
  -e postman/spring-dev.postman_environment.json --env-var baseUrl=http://localhost:8080
```

L'API doit être lancée **avec** `API_KEY=lab11-secret-key`, sinon la requête « Créer sans clé API (401) » échoue.

## Docker (étape 16)

Le `Dockerfile` est multi-étapes :

1. `eclipse-temurin:21-jdk-alpine` : `./mvnw dependency:go-offline` (couche de dépendances mise en cache)
   puis `./mvnw package -DskipTests` ;
2. `eclipse-temurin:21-jre-alpine` : uniquement le jar, exécuté par un utilisateur non root `spring`,
   port 8080 exposé, `HEALTHCHECK` sur `/actuator/health` avec `wget`.

Taille de l'image obtenue : environ **275 Mo** (`docker images lab11/product-api-spring`).

```bash
# construction
docker build -t lab11/product-api-spring:latest .

# exécution avec MySQL sur un réseau Docker dédié
docker network create lab11-net
docker run -d --name lab11-mysql --network lab11-net \
  -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=productdb mysql:8.0
# attendre "ready for connections" dans : docker logs -f lab11-mysql
docker run -d --name product-api-spring --network lab11-net -p 8081:8080 \
  -e SPRING_DATASOURCE_URL='jdbc:mysql://lab11-mysql:3306/productdb?useSSL=false&allowPublicKeyRetrieval=true' \
  -e SPRING_DATASOURCE_USERNAME=root -e SPRING_DATASOURCE_PASSWORD=root \
  -e API_KEY=lab11-secret-key \
  lab11/product-api-spring:latest

# état du healthcheck (starting -> healthy)
docker inspect --format '{{.State.Health.Status}}' product-api-spring
curl http://localhost:8081/actuator/health
```

L'API ne réessaie pas de se connecter : si MySQL n'est pas encore prêt, le conteneur s'arrête.
Avec Docker Compose, utiliser `depends_on` avec `condition: service_healthy` sur le service MySQL.

## Écarts par rapport à l'énoncé

- **Java 21** dans le `pom.xml` et les images Docker, alors que le poste a un JDK 20 et pas de Maven :
  compilation et tests via l'image `maven:3.9-eclipse-temurin-21` (ou `./mvnw` avec un JDK 21).
- **H2 en mode MySQL** pour les tests au lieu de MySQL : aucun conteneur nécessaire pour `mvn test`.
  Le comportement réel sur MySQL a été vérifié séparément (conteneur MySQL 8 + Newman).
- **Clé API** gérée par un `HandlerInterceptor` (pas de Spring Security), comparaison à temps constant ;
  désactivée quand `API_KEY` est vide.
- **Contrat commun aux trois API** : la limite `quantity ≤ 1000` du Lab 2 (`InvalidQuantityException`) a été
  supprimée ; le prix est plafonné à 99 999 999,99 (capacité de `DECIMAL(10,2)`) et arrondi à 2 décimales.
- **Format d'erreur simplifié** : `{status, message, errors}` au lieu de `timestamp/error/path` du Lab 2, pour
  avoir les mêmes réponses que l'API Express. Les routes inconnues (404), méthodes non prévues (405) et corps
  non JSON (415) renvoient aussi ce format.
- **Recherche** : `?name=` sur `GET /api/products` remplace `/search`, qui est conservée mais marquée dépréciée.
- **Spécification au format OpenAPI 3.0.1** (springdoc 2.8 produit du 3.1 par défaut) pour conserver
  `nullable: true` sur la description. Le serveur indiqué dans le fichier exporté est `http://localhost:8081`.
- La collection Postman du Lab 2 a été retirée de ce dossier : la nouvelle est dans `LAB-11/postman/`.
