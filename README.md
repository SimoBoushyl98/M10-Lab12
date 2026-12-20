# LAB 12 – Étude comparative des performances et des architectures backend : Spring Boot, Express.js et Laravel

Trois API REST de produits, au **contrat HTTP identique**, sont déployées avec Docker Compose sur
la même base MySQL, avec les mêmes limites (0,5 CPU et 512 Mo par API). Apache JMeter les met
sous charge (10, 50, 100 et 200 utilisateurs, en lecture puis en écriture) pendant que
`docker stats` relève le CPU et la mémoire. Ce document est le rapport comparatif du lab :
protocole, résultats mesurés, analyse critique et conclusion.

**En bref (200 utilisateurs, 0,5 CPU par API, mesures du 2 décembre 2026) :**

| | Spring Boot | Express.js | Laravel |
|---|---:|---:|---:|
| Débit en lecture (req/s) | 354 | **743** | 64 |
| Temps moyen en lecture (ms) | 517 | **247** | 2 841 |
| Débit en écriture (req/s) | 681 | **771** | 80 |
| Mémoire moyenne sous charge (Mo) | 363 | **40** | 69 |
| Démarrage jusqu'à la 1re réponse (s) | 28,7 | **1,0** | 1,5 |
| Erreurs | 0 % | 0 % | 0 % |

## Sommaire

- [Arborescence](#arborescence)
- [Lancer le banc d'essai](#lancer-le-banc-dessai)
- [Protocole expérimental](#protocole-expérimental)
- [Résultats](#résultats)
- [Analyse critique](#analyse-critique)
- [Architecture et maintenabilité](#architecture-et-maintenabilité)
- [Conclusion](#conclusion)
- [Captures d'écran](#captures-décran)
- [Écarts par rapport à l'énoncé](#écarts-par-rapport-à-lénoncé)

## Arborescence

```text
LAB-12/
├── springboot/            API Spring Boot 3.5 (Java 21) : copie de LAB-11/product-api-spring
├── express/               API Express 5 (Node 20) : copie de LAB-11/product-api-express
├── laravel/               API Laravel 13 (PHP 8.4) minimale, créée pour ce lab (php-fpm + nginx)
├── mysql/
│   ├── 01-schema.sql      table products commune (étape 3)
│   └── 02-seed.sql        50 produits : les 3 de l'énoncé + 47 générés (étape 4)
├── docker-compose.yml     MySQL + 3 API, limites 0,5 CPU / 512 Mo (étape 5)
├── jmeter/
│   ├── Dockerfile         image JMeter 5.6.3 (archive Apache, SHA-512 vérifié)
│   ├── testplan.jmx       plan paramétré : lecture (GET) et écriture (POST → PUT → DELETE)
│   └── results.properties colonnes des .jtl et granularité du rapport HTML
├── scripts/
│   ├── reset_db.sh        remet les 50 produits avant chaque mesure
│   ├── run_benchmark.sh   campagne complète (préchauffage, mesure, docker stats)
│   ├── collect_stats.sh   échantillonnage docker stats (étape 19)
│   ├── collect_logs.sh    logs des 3 conteneurs (étape 19)
│   ├── measure_startup.sh temps de démarrage et mémoire au repos
│   └── summarize.py       tableaux et graphiques (étape 20)
├── results/
│   ├── raw/               24 fichiers .jtl + 24 relevés docker stats de la campagne
│   ├── repeat/            7 scénarios mesurés une seconde fois
│   ├── dashboard-runs/    3 mesures supplémentaires (lecture, 200 utilisateurs)
│   ├── dashboards/        rapports HTML JMeter de ces 3 mesures
│   ├── logs/              logs applicatifs
│   ├── summary.csv / summary.md, startup.csv, cpu_throttling.csv, campaign.log
└── docs/                  graphiques (charts/) et captures d'écran (screenshots/)
```

## Lancer le banc d'essai

Prérequis : Docker 24+ avec Compose, Python 3 avec matplotlib (pour `summarize.py`), `jq` et `curl`.

```bash
cd LAB-12
cp .env.example .env              # puis changer les ports hôtes déjà occupés (ex. SPRING_HOST_PORT=8090)
docker compose up -d --build                    # MySQL + 3 API (les API attendent MySQL "healthy")
docker build -t lab12/jmeter:5.6.3 jmeter       # image JMeter

# Vérification de la connectivité (étape 9) : 50 produits sur chaque API
for p in 8080 3000 8000; do curl -s localhost:$p/api/products | jq length; done

./scripts/run_benchmark.sh                      # 24 mesures, environ 45 minutes
python3 scripts/summarize.py                    # results/summary.* et docs/charts/*.png
./scripts/collect_logs.sh
./scripts/measure_startup.sh                    # redémarre les API : à lancer après la campagne
```

Variables de `run_benchmark.sh` : `USERS` (défaut `10 50 100 200`), `SCENARIOS` (`read write`),
`APIS` (`spring express laravel`), `DURATION` (60 s), `WARMUP` (30 s), `OUT` (`results/raw`).
Exemple d'une seule mesure : `USERS=50 SCENARIOS=read APIS=express ./scripts/run_benchmark.sh`.

Rapport HTML JMeter d'un fichier de résultats (étape 20) :

```bash
docker run --rm -v "$PWD/jmeter":/tests -v "$PWD/results":/results lab12/jmeter:5.6.3 \
  -q /tests/results.properties -g /results/dashboard-runs/express_read_200.jtl -o /results/dashboards/express_read_200
```

## Protocole expérimental

### Environnement

| Élément | Valeur |
|---|---|
| Machine | Apple M1 Pro (8 cœurs), macOS |
| Docker | Docker Desktop, moteur 29.2, VM de 8 CPU et 8 Go |
| Limites par API | `cpus: 0.5`, `memory: 512M` (`deploy.resources.limits`) |
| MySQL | 8.0, non limité, base `products_db` partagée |
| Générateur de charge | JMeter 5.6.3 non-GUI, dans un conteneur sur le réseau du banc |
| Spring Boot | 3.5.7, Java 21 (Temurin JRE, alpine), Tomcat, Hibernate, HikariCP (10 connexions) |
| Express | 5.3, Node 20 (alpine), mysql2 (pool de 10 connexions), `NODE_ENV=production` |
| Laravel | 13.45, PHP 8.4 php-fpm (10 processus fixes) + nginx, opcache, caches de config et de routes, `APP_ENV=production` |

Huit autres conteneurs, sans lien avec le lab, tournaient aussi sur la machine (bruit de fond possible).

### Équité

- **Même contrat** : `GET /api/products` renvoie le même tableau JSON de 50 objets
  `{id, name, description, price, quantity}` sur les trois API (vérifié à l'étape 9 : premier
  objet identique octet pour octet) ; POST renvoie 201, PUT 200, DELETE 204.
- **Mêmes données** : table créée par un seul script SQL ; aucune API ne crée de schéma ni de
  données de démonstration (`ddl-auto=none`, `DB_AUTO_MIGRATE=false`, pas de migration Laravel).
- **Mêmes ressources** : 0,5 CPU et 512 Mo par API ; 10 connexions simultanées à MySQL pour chacune
  (HikariCP, pool mysql2, 10 processus php-fpm au lieu des 5 par défaut).
- **Sans authentification** : ni clé API ni token, pour mesurer le framework et non la sécurité.

### Scénarios (étapes 10 à 18)

| Scénario | Groupe JMeter | Requêtes |
|---|---|---|
| Lecture | « Lecture : GET /api/products » | `GET /api/products` en boucle (réponse de 50 produits) |
| Écriture | « Écriture : POST, PUT, DELETE » | à chaque itération : `POST` (id extrait par JSONPath), `PUT /api/products/{id}`, `DELETE /api/products/{id}` |

- Paliers : 10, 50, 100 et 200 utilisateurs ; montée en charge de 5 s (10 et 50) ou 10 s (100 et 200).
- Durée : 60 s par mesure, montée comprise, sans temps de réflexion (chaque utilisateur
  renvoie sa requête dès la réponse reçue : test de capacité maximale).
- Chaque utilisateur supprime ce qu'il crée : la table garde environ 50 lignes pendant l'écriture.
- Avant chaque mesure : remise à zéro de la table (`reset_db.sh`), puis **30 s de préchauffage** à
  10 utilisateurs sur le même scénario (JIT de la JVM, opcache, pools), puis nouvelle remise à zéro.
- Ordre : par palier, puis par scénario, puis Spring → Express → Laravel ; 5 s de pause entre deux mesures.
- Mesures : chaque échantillon JMeter (`.jtl`), et `docker stats` toutes les ~2 s pendant la mesure.

## Résultats

24 mesures, **aucune erreur** (0 % d'échecs, aucune réponse 5xx). Tableaux complets générés par
`scripts/summarize.py` ([`results/summary.md`](results/summary.md), [`results/summary.csv`](results/summary.csv)).

### Lecture : GET /api/products

![Lecture](docs/charts/read.png)

| Utilisateurs | Framework | Requêtes | Moy. (ms) | P50 (ms) | P95 (ms) | P99 (ms) | Débit (req/s) | CPU moy. (%) | Mém. moy. (Mo) |
|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 10 | Spring Boot | 12 450 | 46,1 | 7 | 102 | 194 | 207,7 * | 48,6 | 289 |
| 10 | Express.js | 69 279 | 8,3 | 3 | 56 | 72 | 1 156,1 | 47,7 | 35 |
| 10 | Laravel | 3 998 | 144,1 | 104 | 297 | 542 | 66,7 | 46,0 | 59 |
| 50 | Spring Boot | 25 938 | 110,9 | 98 | 296 | 401 | 431,7 | 45,4 | 307 |
| 50 | Express.js | 44 976 | 64,0 | 77 | 109 | 175 | 749,8 | 46,7 | 35 |
| 50 | Laravel | 3 771 | 766,6 | 701 | 1 482 | 2 097 | 62,4 | 46,9 | 60 |
| 100 | Spring Boot | 23 083 | 239,1 | 197 | 699 | 1 100 | 383,4 | 46,8 | 331 |
| 100 | Express.js | 36 022 | 153,6 | 112 | 306 | 885 | 596,5 | 47,0 | 38 |
| 100 | Laravel | 3 545 | 1 579,2 | 1 501 | 2 609 | 4 493 | 57,5 | 46,9 | 68 |
| 200 | Spring Boot | 21 377 | 517,3 | 396 | 1 698 | 2 705 | 353,6 | 46,0 | 363 |
| 200 | Express.js | 44 749 | 247,0 | 223 | 389 | 530 | 742,9 | 44,6 | 40 |
| 200 | Laravel | 3 991 | 2 840,7 | 2 802 | 4 910 | 6 608 | 63,5 | 45,1 | 69 |

\* JVM pas encore entièrement compilée par le JIT : re-mesurée plus tard, la même configuration
donne **599 req/s** (voir [Reproductibilité](#reproductibilité)).

### Écriture : POST + PUT + DELETE

![Écriture](docs/charts/write.png)

| Utilisateurs | Framework | Requêtes | Moy. (ms) | P50 (ms) | P95 (ms) | P99 (ms) | Débit (req/s) | CPU moy. (%) | Mém. moy. (Mo) |
|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 10 | Spring Boot | 9 377 | 61,2 | 58 | 182 | 289 | 156,3 * | 46,0 | 299 |
| 10 | Express.js | 34 901 | 16,4 | 8 | 53 | 88 | 582,6 | 42,9 | 35 |
| 10 | Laravel | 5 188 | 111,1 | 99 | 205 | 396 | 86,3 | 48,1 | 59 |
| 50 | Spring Boot | 30 936 | 93,0 | 93 | 204 | 308 | 515,6 | 46,8 | 309 |
| 50 | Express.js | 43 504 | 66,1 | 75 | 118 | 208 | 726,7 | 46,2 | 37 |
| 50 | Laravel | 4 710 | 613,9 | 590 | 1 211 | 2 042 | 77,8 | 47,5 | 62 |
| 100 | Spring Boot | 38 057 | 144,9 | 115 | 313 | 502 | 633,3 | 46,8 | 335 |
| 100 | Express.js | 47 589 | 115,9 | 107 | 200 | 279 | 792,4 | 45,5 | 37 |
| 100 | Laravel | 5 209 | 1 068,0 | 1 101 | 1 597 | 2 301 | 85,5 | 46,8 | 68 |
| 200 | Spring Boot | 41 079 | 269,1 | 286 | 594 | 897 | 681,5 | 47,3 | 365 |
| 200 | Express.js | 46 408 | 238,2 | 229 | 390 | 612 | 770,8 | 46,4 | 39 |
| 200 | Laravel | 4 979 | 2 259,0 | 2 206 | 4 797 | 6 753 | 80,0 | 47,9 | 70 |

\* re-mesurée après préchauffage complet : **550 req/s**, 17 ms en moyenne.

Les trois requêtes d'une itération ont des temps proches (détail dans `results/summary.md`) ;
le DELETE d'Express est le plus rapide : une seule requête SQL, alors que POST et PUT relisent la ligne écrite.

### Ressources

![Ressources](docs/charts/resources.png)

| | Spring Boot | Express.js | Laravel |
|---|---:|---:|---:|
| CPU moyen pendant les mesures | 45 à 49 % | 43 à 48 % | 45 à 48 % |
| Mémoire sous charge (moyenne, 10 → 200 utilisateurs) | 289 → 365 Mo | 35 → 40 Mo | 59 → 70 Mo |
| Mémoire au repos (10 s après le démarrage) | 223 Mo | 15 Mo | 44 Mo |
| Démarrage jusqu'à la 1re réponse 200 (3 essais) | 34,0 / 28,7 / 28,3 s | 1,6 / 1,0 / 1,0 s | 2,8 / 1,5 / 1,5 s |
| Taille de l'image Docker | 275 Mo | 157 Mo | 126 Mo |
| Périodes CFS où le conteneur a été bridé (`cpu.stat`) | 58 % | 87 % | 88 % |

- Les trois API atteignent la limite de **0,5 CPU** à tous les paliers : le CPU est la ressource
  qui limite le débit. MySQL, non limité, n'a jamais dépassé 44 % d'un cœur en moyenne
  (`mysql_cpu_avg` dans `summary.csv`) : la base n'est pas le goulot d'étranglement.
- La dernière ligne vient de `/sys/fs/cgroup/cpu.stat` (`nr_throttled / nr_periods`) relevé à la
  fin de la campagne : le noyau a suspendu les conteneurs une fois leur quota de 50 ms par période
  de 100 ms consommé.

### Reproductibilité

Sept scénarios ont été mesurés une seconde fois après la campagne (`results/repeat/`) :

| Scénario | Débit 1 | Débit 2 | Écart | Moy. 1 (ms) | Moy. 2 (ms) |
|---|---:|---:|---:|---:|---:|
| Express, lecture, 10 utilisateurs | 1 156,1 | 1 188,0 | +3 % | 8,3 | 8,1 |
| Express, lecture, 200 utilisateurs | 742,9 | 720,9 | −3 % | 247,0 | 253,6 |
| Laravel, lecture, 10 utilisateurs | 66,7 | 65,2 | −2 % | 144,1 | 147,4 |
| Laravel, lecture, 200 utilisateurs | 63,5 | 68,2 | +8 % | 2 840,7 | 2 631,5 |
| Spring Boot, lecture, 200 utilisateurs | 353,6 | 344,5 | −3 % | 517,3 | 531,6 |
| **Spring Boot, lecture, 10 utilisateurs** | 207,7 | **599,4** | **+189 %** | 46,1 | 16,0 |
| **Spring Boot, écriture, 10 utilisateurs** | 156,3 | **550,5** | **+252 %** | 61,2 | 17,3 |

Une troisième mesure de la lecture à 200 utilisateurs (`results/dashboard-runs/`) donne 358 req/s
(Spring), 795 req/s (Express) et 63 req/s (Laravel). Hors Spring à 10 utilisateurs, l'écart entre
deux mesures reste sous 10 %. Les deux mesures Spring à 10 utilisateurs, les premières de la
campagne, sont faussées par le préchauffage : 30 s ne suffisent pas au compilateur JIT avec
0,5 CPU (voir l'analyse).

### Contrôle par la loi de Little

En système fermé sans temps de réflexion, le temps de réponse moyen W doit valoir N / X
(N utilisateurs, X débit). Les mesures le vérifient à 11 % près, par exemple à 200 utilisateurs
en lecture : Spring 566 ms prévus / 517 mesurés, Express 269 / 247, Laravel 3 152 / 2 841 (l'écart
vient de la montée en charge, incluse dans la durée). Les chiffres sont donc cohérents entre eux :
un temps de réponse élevé n'est que la file d'attente d'une API dont le débit est saturé.

### Critères de l'énoncé

| Critère | Spring Boot | Express.js | Laravel |
|---|---|---|---|
| 10 utilisateurs, GET : moyenne < 200 ms, aucune 5xx (étape 11) | ✓ (46 ms ; 16 ms préchauffé) | ✓ (8 ms) | ✓ (144 ms) |
| 200 utilisateurs, écriture : réponse < 500 ms, erreurs < 2 % (étape 18) | ✓ en moyenne (269 ms), ✗ au P95 (594 ms) | ✓ (238 ms, P95 390 ms) | ✗ (2 259 ms) |

## Analyse critique

### Performances intrinsèques

- **Express.js (boucle d'événements).** Un seul thread traite toutes les connexions et attend MySQL
  sans bloquer ; le code fait peu de travail par requête (SQL écrit à la main, `JSON.stringify`).
  Avec un demi-cœur, c'est le modèle le plus économe : meilleur débit (600 à 1 200 req/s) et
  mémoire minimale (15 à 40 Mo). Le débit baisse de 1 156 à environ 750 req/s au-delà de
  10 utilisateurs : plus de connexions ouvertes, plus de travail réseau pour le même demi-cœur.
- **Spring Boot (JVM, un thread par requête).** Une fois compilé par le JIT, Spring sert
  600 req/s à 10 utilisateurs. Mais lire 50 produits coûte cher : Hibernate crée 50 entités, les
  convertit en DTO, puis Jackson les sérialise. Sous forte concurrence, les 200 threads Tomcat se
  partagent un demi-cœur, avec en plus le ramasse-miettes : la lecture plafonne vers 350 req/s,
  alors que l'écriture (une seule ligne par requête) atteint 680 req/s. La JVM coûte aussi en
  mémoire (220 Mo au repos, 365 Mo sous charge) et en démarrage (28 s avec 0,5 CPU).
- **Laravel (PHP sans état, php-fpm).** Chaque requête reconstruit l'application (conteneur de
  services, fournisseurs, routage, Eloquent) puis l'oublie. Même avec opcache et les caches de
  configuration et de routes, cela coûte environ 7 ms de CPU par requête : 60 à 85 req/s au maximum
  sur un demi-cœur (500 ms de CPU par seconde), atteints dès 10 utilisateurs. Au-delà, les requêtes attendent leur tour dans
  nginx et php-fpm : le temps de réponse croît proportionnellement au nombre d'utilisateurs
  (2,8 s à 200), sans aucune erreur. En contrepartie, Laravel démarre en 1,5 s et reste sous 70 Mo.

### Effets de configuration

- **Quota CPU (CFS).** `cpus: 0.5` accorde 50 ms de CPU par période de 100 ms. Un processus
  multi-thread (JVM, Tomcat) peut épuiser ce quota en quelques millisecondes sur plusieurs cœurs,
  puis rester gelé jusqu'à la période suivante : d'où des temps de réponse groupés autour de
  100 ms (P95 de 102 ms pour Spring à 10 utilisateurs, P50 de 104 ms pour Laravel). `cpu.stat`
  montre que 58 à 88 % des périodes ont été bridées.
- **Préchauffage de la JVM.** Avec un demi-cœur, le compilateur JIT entre en concurrence avec
  les requêtes : 30 s de préchauffage à 10 utilisateurs ne suffisent pas (+189 % de débit à la
  re-mesure). Une JVM en production doit être préchauffée plus longtemps, avoir plus de CPU au
  démarrage, ou être compilée à l'avance (GraalVM native image, AppCDS).
- **Pools.** 10 connexions MySQL pour chaque API ; php-fpm passé de 5 à 10 processus. Le pool
  par défaut aurait limité Laravel à 5 requêtes simultanées.
- **Modes d'exécution.** Laravel est mesuré en php-fpm classique. Laravel Octane (Swoole,
  FrankenPHP, RoadRunner) garde l'application en mémoire entre les requêtes et supprime le coût
  de démarrage par requête ; c'est le premier levier à tester. Express pourrait utiliser plusieurs
  cœurs avec `cluster` ou PM2 (sans effet avec 0,5 CPU). Spring pourrait utiliser les threads
  virtuels de Java 21 (`spring.threads.virtual.enabled=true`).

### Limites matérielles

- Le banc tourne sur un portable (Apple M1 Pro, Docker Desktop avec 8 CPU et 8 Go), pas sur
  « 1 CPU partagé et 2 Go » comme dans l'énoncé : les limites par conteneur rendent la comparaison
  équitable, mais les valeurs absolues dépendent de la machine.
- JMeter, MySQL et les API partagent la même VM ; JMeter n'est pas limité (la VM a 8 cœurs et les
  trois API n'en ont que 0,5 chacune), mais il consomme des ressources de la même machine.
- Huit conteneurs étrangers au lab tournaient en même temps : leur activité éventuelle n'a pas été mesurée.

### Biais potentiels

- **Ordre des tests.** Les conteneurs ne sont pas redémarrés entre deux mesures : la JVM accumule
  son optimisation au fil de la campagne, ce qui a pénalisé les premières mesures de Spring.
  Les re-mesures corrigent ce biais pour 10 utilisateurs.
- **Une mesure par configuration**, plus 10 re-mesures : l'écart observé est de ±3 à 8 % ; une
  étude rigoureuse ferait au moins 3 répétitions par configuration et un intervalle de confiance.
- **Jeu de données petit** (50 lignes, tout en cache dans MySQL) : on mesure le coût du framework
  bien plus que celui de la base ; avec de vraies requêtes (jointures, index, milliers de lignes),
  les écarts se réduiraient.
- **Sans temps de réflexion** : test de capacité, pas de trafic réaliste ; un vrai trafic avec des
  pauses de quelques secondes resterait sous la saturation bien plus longtemps.
- **Applications pas strictement identiques** : Spring et Express viennent du LAB 11 (Swagger,
  actuator, intercepteur de clé API désactivé) ; l'application Laravel est minimale.
- **Cache HTTP** : aucun (ni ETag, ni cache de réponse) ; chaque requête atteint l'API et MySQL.

## Architecture et maintenabilité

| Critère | Spring Boot | Express.js | Laravel |
|---|---|---|---|
| Langage, typage | Java 21, statique, compilé | JavaScript, dynamique | PHP 8.4, typage progressif |
| Modèle d'exécution | JVM longue durée, un thread par requête | boucle d'événements mono-thread | un processus php-fpm par requête, sans état |
| Accès aux données | JPA / Hibernate (ORM, repository) | SQL écrit à la main (mysql2) | Eloquent (Active Record) |
| Structure imposée | forte (contrôleur, service, repository, DTO) | libre (à organiser soi-même) | forte, conventions du framework |
| Code écrit pour cette API (hors tests) | 761 lignes, 15 fichiers (avec Swagger, clé API, seed du LAB 11) | 567 lignes, 9 fichiers (idem) | 157 lignes, 5 fichiers |
| Dépendances directes | 6 + 2 de test (starters Maven) | 4 + 2 de développement | 3 + 7 de développement |
| Validation | Bean Validation (`@Valid`, `@NotBlank`) | fonction écrite à la main | Form Request |
| Tests | JUnit 5 + MockMvc | Mocha + Supertest | PHPUnit + client HTTP de test |
| Démarrage / mémoire au repos | 28 s / 223 Mo | 1 s / 15 Mo | 1,5 s / 44 Mo |
| Courbe d'apprentissage | élevée (annotations, injection, JPA) | faible au départ, plus de choix à faire | modérée, très productive |

Laravel produit l'API avec le moins de code (le framework fournit validation, ORM, routage et
gestion d'erreurs), au prix du débit par cœur. Express demande le plus de décisions et de code
d'infrastructure, mais il est le plus économe. Spring offre le cadre le plus structuré et typé, et
l'écosystème le plus large (sécurité, transactions, observabilité) : il est adapté aux grosses
équipes et aux applications de longue durée, moins aux conteneurs très petits ou très éphémères.

## Conclusion

Aucune technologie ne domine dans tous les cas.

- Avec très peu de CPU et beaucoup de connexions (micro-services, conteneurs de 0,5 CPU), **Express**
  donne le meilleur débit et la plus petite empreinte mémoire.
- Pour une application de longue durée qui dispose d'au moins un cœur, **Spring Boot** tient la
  charge (680 req/s en écriture) une fois la JVM chaude ; il faut prévoir son démarrage lent et sa
  mémoire.
- **Laravel** en php-fpm est le plus rapide à écrire et démarre vite, mais il plafonne à environ
  60 à 85 req/s par demi-cœur : on le met à l'échelle en ajoutant des processus et des CPU, ou avec
  Laravel Octane.

Le choix dépend du contexte métier, des compétences de l'équipe et des exigences de montée en
charge. Les mesures, plus que les intuitions, permettent de dimensionner : avec ce banc, on peut
rejouer n'importe quel scénario après un changement de configuration.

## Captures d'écran

### Conteneurs et limites (0,5 CPU = 500 000 000 nano-CPU, 512 Mo)

![compose](docs/screenshots/01-compose-limits.png)

### Connectivité : même réponse sur les trois API (étape 9)

![connectivité](docs/screenshots/02-connectivity.png)

### Exécution de JMeter en ligne de commande

![JMeter CLI](docs/screenshots/03-jmeter-cli-run.png)

### Déroulement de la campagne

![campagne](docs/screenshots/04-campaign-log.png)

### docker stats pendant une mesure et bridage CPU (étape 19)

![docker stats](docs/screenshots/05-docker-stats.png)

### Temps de démarrage et mémoire au repos

![démarrage](docs/screenshots/06-startup-memory.png)

### Résumé des 24 mesures (étape 20)

![summary](docs/screenshots/07-summary-csv.png)

### Rapport HTML JMeter (Express, lecture, 200 utilisateurs)

![dashboard](docs/screenshots/08-jmeter-dashboard.png)

### Temps de réponse au fil du test (Spring, lecture, 200 utilisateurs)

![over time](docs/screenshots/09-jmeter-response-time-over-time.png)

## Écarts par rapport à l'énoncé

- **Ports hôtes.** Spring est publié sur 8080 par défaut, mais ce port était occupé sur la machine
  de test : `SPRING_HOST_PORT=8090` dans `.env` (et MySQL sur 3316). JMeter, dans le réseau Docker,
  utilise toujours `spring:8080`, `express:3000` et `laravel:8000`.
- **Laravel en php-fpm + nginx** au lieu de `php artisan serve`, qui est un serveur de
  développement : le comparer à Tomcat et à Node aurait faussé l'étude. L'énoncé lançait aussi
  `php artisan migrate` pendant le build de l'image, alors que MySQL n'est pas accessible à ce
  moment-là ; ici la table vient du script SQL.
- **Dockerfiles multi-étapes.** L'image Spring compile elle-même le jar (l'énoncé copiait un jar
  construit à part) ; l'image Express n'embarque pas les dépendances de développement.
- **Jeu de données** : les 3 produits de l'énoncé plus 47 générés (50 au total), pour que
  `GET /api/products` renvoie une réponse de taille réaliste ; les colonnes `description`,
  `quantity` et `updated_at` sont ajoutées, car les API des labs précédents les utilisent.
- **Plan JMeter unique** (`testplan.jmx`) paramétré par `-J` au lieu d'un fichier par scénario ;
  l'écriture enchaîne POST → PUT → DELETE sur le produit créé, pour que la table ne grossisse pas.
- **Préchauffage, re-mesures, loi de Little, bridage CPU et temps de démarrage** : ajoutés pour
  rendre l'analyse plus solide ; ils ne sont pas demandés par l'énoncé.
- **Le tableau « fictif » de l'étape 20** est remplacé par les valeurs mesurées.
