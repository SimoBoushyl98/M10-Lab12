#!/bin/sh
# Démarrage du conteneur Laravel du LAB 12 : la table products existe déjà (mysql/01-schema.sql), pas de migration.
set -e
cd /var/www/html

# Sans APP_KEY fournie, une clé est générée pour la durée du conteneur
if [ -z "$APP_KEY" ]; then
    export APP_KEY="$(php artisan key:generate --show)"
fi

# Caches de configuration et de routes : Laravel ne relit plus .php de config à chaque requête
php artisan config:cache
php artisan route:cache

# php-fpm en arrière-plan, nginx au premier plan (PID 1)
php-fpm -D
exec nginx -g 'daemon off;'
