#!/usr/bin/env bash
# LAB 12 – étape 19 : enregistre les logs applicatifs des trois conteneurs après la campagne de tests.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p results/logs

for app in spring express laravel; do
    docker logs "${app}_app" > "results/logs/logs_${app}.txt" 2>&1
done
echo "Logs écrits dans results/logs/"
