#!/usr/bin/env bash
# LAB 12 – étapes 11 à 18 : lance chaque scénario JMeter (API × lecture/écriture × nombre d'utilisateurs)
# et collecte docker stats pendant chaque mesure. Variables : USERS, SCENARIOS, APIS, DURATION, WARMUP, OUT.
set -euo pipefail
cd "$(dirname "$0")/.."

USERS="${USERS:-10 50 100 200}"
SCENARIOS="${SCENARIOS:-read write}"
APIS="${APIS:-spring express laravel}"
DURATION="${DURATION:-60}"   # secondes de mesure, montée en charge comprise (comme ThreadGroup.duration)
WARMUP="${WARMUP:-30}"       # préchauffage non mesuré : JIT de la JVM (lent avec 0,5 CPU), opcache de PHP, pools de connexions
OUT="${OUT:-results/raw}"
JMETER_IMAGE="lab12/jmeter:5.6.3"

# ── Paramètres par API (bash 3.2 de macOS : pas de tableaux associatifs) ──
port_of() { case "$1" in spring) echo 8080 ;; express) echo 3000 ;; laravel) echo 8000 ;; esac; }
# Montée en charge : 5 s jusqu'à 50 utilisateurs (énoncé), 10 s au-delà
rampup_of() { if [ "$1" -ge 100 ]; then echo 10; else echo 5; fi; }

# JMeter tourne dans le réseau Docker du banc : il appelle spring:8080, express:3000, laravel:8000
run_jmeter() {
    docker run --rm --network lab12_default \
        -v "$PWD/jmeter":/tests -v "$PWD/$OUT":/results \
        "$JMETER_IMAGE" -n -t /tests/testplan.jmx -q /tests/results.properties "$@" > /dev/null
}

mkdir -p "$OUT"
for users in $USERS; do
    for scenario in $SCENARIOS; do
        for api in $APIS; do
            run="${api}_${scenario}_${users}"
            echo "$(date +%T)  ${run}"

            # Un seul groupe de threads actif selon le scénario
            if [ "$scenario" = "read" ]; then read_threads=$users; write_threads=0; else read_threads=0; write_threads=$users; fi
            if [ "$scenario" = "read" ]; then warm_read=10; warm_write=0; else warm_read=0; warm_write=10; fi

            # JMeter ajoute à un .jtl existant : on repart de fichiers vides pour ne pas mélanger deux mesures
            rm -f "$OUT/${run}.jtl" "$OUT/${run}.log" "$OUT/warmup.jtl"

            # Préchauffage : 10 utilisateurs sur le même scénario (les chemins POST/PUT/DELETE sont aussi compilés), résultats jetés
            ./scripts/reset_db.sh
            run_jmeter -Jhost="$api" -Jport="$(port_of "$api")" -Jread_threads="$warm_read" -Jwrite_threads="$warm_write" \
                -Jrampup=1 -Jduration="$WARMUP" -l /results/warmup.jtl
            rm -f "$OUT/warmup.jtl"

            # Même état de départ pour chaque mesure : 50 produits
            ./scripts/reset_db.sh

            ./scripts/collect_stats.sh "$OUT/stats_${run}.csv" &
            sampler=$!
            run_jmeter -Jhost="$api" -Jport="$(port_of "$api")" -Jread_threads="$read_threads" -Jwrite_threads="$write_threads" \
                -Jrampup="$(rampup_of "$users")" -Jduration="$DURATION" -l "/results/${run}.jtl" -j "/results/${run}.log"
            kill "$sampler" 2>/dev/null || true
            wait "$sampler" 2>/dev/null || true

            # Laisse retomber CPU et connexions avant la mesure suivante
            sleep 5
        done
    done
done
echo "$(date +%T)  terminé : résultats dans $OUT"
