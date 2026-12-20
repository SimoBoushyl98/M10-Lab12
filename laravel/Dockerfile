# Image Docker de l'API Laravel du LAB 12 : php-fpm + nginx, en mode production (opcache, caches, sans dev).

# ── Étape 1 : dépendances PHP de production ──
FROM php:8.4-fpm-alpine AS vendor
WORKDIR /var/www/html
COPY --from=composer:2 /usr/bin/composer /usr/bin/composer
COPY composer.json composer.lock ./
RUN composer install --no-dev --no-scripts --no-autoloader --no-interaction --prefer-dist
COPY . .
RUN composer dump-autoload --optimize --no-dev && php artisan package:discover --ansi

# ── Étape 2 : image d'exécution ──
FROM php:8.4-fpm-alpine
WORKDIR /var/www/html

# nginx pour HTTP, pdo_mysql pour MySQL, opcache pour garder le bytecode en mémoire
RUN apk add --no-cache nginx \
    && docker-php-ext-install pdo_mysql opcache \
    && rm -rf /usr/src/php*

COPY docker/nginx.conf /etc/nginx/http.d/default.conf
COPY docker/php.ini /usr/local/etc/php/conf.d/zz-bench.ini
COPY docker/php-fpm-pool.conf /usr/local/etc/php-fpm.d/zz-pool.conf
COPY docker/entrypoint.sh /usr/local/bin/entrypoint
COPY --from=vendor --chown=www-data:www-data /var/www/html /var/www/html

# php-fpm (www-data) écrit les caches et les logs
RUN chmod +x /usr/local/bin/entrypoint \
    && mkdir -p storage/framework/cache/data storage/framework/sessions storage/framework/views storage/logs \
    && chown -R www-data:www-data storage bootstrap/cache

EXPOSE 8000
HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=5 \
    CMD wget -qO- http://127.0.0.1:8000/up >/dev/null || exit 1

ENTRYPOINT ["entrypoint"]
