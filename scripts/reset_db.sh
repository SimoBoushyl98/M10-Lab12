#!/usr/bin/env bash
# LAB 12 – étape 12 : remet la table products à ses 50 lignes de départ avant chaque scénario.
set -euo pipefail
cd "$(dirname "$0")/.."

# MYSQL_PWD évite l'avertissement « password on the command line »
docker compose exec -T -e MYSQL_PWD=root mysql mysql -uroot products_db < mysql/02-seed.sql
