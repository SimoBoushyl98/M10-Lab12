#!/usr/bin/env bash
# Mesure, pour chaque API, le temps de démarrage (docker start → première réponse 200 sur /api/products)
# et la mémoire au repos 10 s plus tard. 3 essais par API ; résultats dans results/startup.csv.
set -euo pipefail
cd "$(dirname "$0")/.."

# Ports hôtes éventuellement surchargés dans .env (ex. SPRING_HOST_PORT=8090)
if [ -f .env ]; then set -a; . ./.env; set +a; fi
port_of() { case "$1" in spring) echo "${SPRING_HOST_PORT:-8080}" ;; express) echo "${EXPRESS_HOST_PORT:-3000}" ;; laravel) echo "${LARAVEL_HOST_PORT:-8000}" ;; esac; }
now() { perl -MTime::HiRes=time -e 'printf "%.3f\n", time'; }   # date +%N n'existe pas sur macOS

echo "api;essai;demarrage_s;memoire_repos" > results/startup.csv
for api in spring express laravel; do
    for attempt in 1 2 3; do
        docker stop "${api}_app" > /dev/null
        start=$(now)
        docker start "${api}_app" > /dev/null
        # Interroge l'API toutes les 100 ms jusqu'à la première réponse 200
        until [ "$(curl -s -o /dev/null -w '%{http_code}' "http://localhost:$(port_of "$api")/api/products")" = "200" ]; do
            sleep 0.1
        done
        elapsed=$(perl -e "printf '%.2f', $(now) - $start")
        sleep 10
        mem=$(docker stats --no-stream --format '{{.MemUsage}}' "${api}_app" | cut -d/ -f1 | tr -d ' ')
        echo "${api};${attempt};${elapsed};${mem}" | tee -a results/startup.csv
    done
done
