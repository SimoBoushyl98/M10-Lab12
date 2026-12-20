#!/usr/bin/env bash
# LAB 12 – étape 19 : échantillonne docker stats (CPU, mémoire, réseau, disque) jusqu'à ce qu'on arrête le script.
# Usage : scripts/collect_stats.sh results/raw/stats_spring_read_10.csv &
set -euo pipefail
out="$1"

# Arrêt propre quand run_benchmark.sh envoie SIGTERM à la fin du test
trap 'exit 0' TERM INT

echo "timestamp;container;cpu;mem_usage;net_io;block_io" > "$out"
while true; do
    ts=$(date +%s)
    # Même format que l'énoncé, précédé de l'horodatage de l'échantillon
    docker stats --no-stream --format "{{.Container}};{{.CPUPerc}};{{.MemUsage}};{{.NetIO}};{{.BlockIO}}" \
        spring_app express_app laravel_app mysql_lab | sed "s/^/${ts};/" >> "$out"
done
