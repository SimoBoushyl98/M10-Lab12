"""LAB 12 – étape 20 : agrège les résultats JMeter (.jtl) et docker stats en tableaux et graphiques.

Entrées  : results/raw/<api>_<scenario>_<users>.jtl et stats_<api>_<scenario>_<users>.csv
Sorties  : results/summary.csv, results/summary.md, docs/charts/*.png

Usage : python3 scripts/summarize.py   (depuis le dossier LAB-12)
"""
import csv
import glob
import math
import os
import re
from collections import defaultdict

import matplotlib

matplotlib.use("Agg")  # rendu PNG sans affichage
import matplotlib.pyplot as plt  # noqa: E402

RAW = "results/raw"
REPEAT = "results/repeat"  # seconde mesure de quelques scénarios (reproductibilité)
CHARTS = "docs/charts"
APIS = ["spring", "express", "laravel"]
LABELS = {"spring": "Spring Boot", "express": "Express.js", "laravel": "Laravel"}
SCENARIOS = {"read": "Lecture (GET)", "write": "Écriture (POST + PUT + DELETE)"}
# Palette catégorielle validée (slots 1-3) : bleu, orange, aqua, toujours dans cet ordre
COLORS = {"spring": "#257de0", "express": "#f47230", "laravel": "#00b894"}
TEXT, TEXT_2, GRID = "#191919", "#666666", "#e6e6e6"


# ── Lecture des fichiers ─────────────────────────────────────────────
def percentile(sorted_values, p):
    """Percentile par rang le plus proche (méthode utilisée par le rapport JMeter)."""
    if not sorted_values:
        return 0
    rank = max(1, math.ceil(p / 100 * len(sorted_values)))
    return sorted_values[rank - 1]


def jtl_metrics(path):
    """Statistiques d'un fichier .jtl : temps de réponse, débit, erreurs, détail par requête."""
    with open(path, newline="") as fh:
        rows = list(csv.DictReader(fh))
    elapsed = sorted(int(r["elapsed"]) for r in rows)
    start = min(int(r["timeStamp"]) for r in rows)
    end = max(int(r["timeStamp"]) + int(r["elapsed"]) for r in rows)
    errors = sum(1 for r in rows if r["success"] != "true")
    # Codes HTTP 5xx comptés à part (critère de l'énoncé : aucune erreur 5xx)
    errors_5xx = sum(1 for r in rows if r["responseCode"].startswith("5"))
    per_label = defaultdict(list)
    for r in rows:
        per_label[r["label"]].append(int(r["elapsed"]))
    return {
        "samples": len(rows),
        "avg_ms": sum(elapsed) / len(elapsed),
        "p50_ms": percentile(elapsed, 50),
        "p95_ms": percentile(elapsed, 95),
        "p99_ms": percentile(elapsed, 99),
        "max_ms": elapsed[-1],
        "throughput": len(rows) / ((end - start) / 1000),
        "error_pct": 100 * errors / len(rows),
        "errors_5xx": errors_5xx,
        "per_label_avg": {label: sum(v) / len(v) for label, v in per_label.items()},
    }


def to_mib(text):
    """Convertit '225.9MiB' / '1.2GiB' / '512KiB' en MiB."""
    match = re.match(r"([\d.]+)\s*([KMG]i?B|B)", text.strip())
    value, unit = float(match.group(1)), match.group(2)
    return value * {"B": 1 / 1048576, "KiB": 1 / 1024, "MiB": 1, "GiB": 1024}[unit]


def stats_metrics(path, container):
    """CPU (% d'un cœur) et mémoire (MiB) moyens et maximaux d'un conteneur pendant la mesure."""
    cpu, mem = [], []
    with open(path, newline="") as fh:
        for row in csv.DictReader(fh, delimiter=";"):
            if row["container"] == container:
                cpu.append(float(row["cpu"].rstrip("%")))
                mem.append(to_mib(row["mem_usage"].split("/")[0]))
    if not cpu:
        return {"cpu_avg": 0, "cpu_max": 0, "mem_avg": 0, "mem_max": 0}
    return {"cpu_avg": sum(cpu) / len(cpu), "cpu_max": max(cpu), "mem_avg": sum(mem) / len(mem), "mem_max": max(mem)}


# ── Agrégation ───────────────────────────────────────────────────────
def collect():
    results = []
    for path in glob.glob(f"{RAW}/*_*_*.jtl"):
        api, scenario, users = os.path.basename(path)[:-4].split("_")
        stats_path = f"{RAW}/stats_{api}_{scenario}_{users}.csv"
        row = {"api": api, "scenario": scenario, "users": int(users), **jtl_metrics(path)}
        row.update(stats_metrics(stats_path, f"{api}_app"))
        row["mysql_cpu_avg"] = stats_metrics(stats_path, "mysql_lab")["cpu_avg"]
        results.append(row)
    return sorted(results, key=lambda r: (r["scenario"], r["users"], APIS.index(r["api"])))


def write_csv(results):
    fields = ["api", "scenario", "users", "samples", "avg_ms", "p50_ms", "p95_ms", "p99_ms", "max_ms",
              "throughput", "error_pct", "errors_5xx", "cpu_avg", "cpu_max", "mem_avg", "mem_max", "mysql_cpu_avg"]
    with open("results/summary.csv", "w", newline="") as fh:
        writer = csv.DictWriter(fh, fieldnames=fields, extrasaction="ignore")
        writer.writeheader()
        for r in results:
            writer.writerow({k: round(v, 2) if isinstance(v, float) else v for k, v in r.items() if k in fields})


def write_markdown(results):
    """Tableaux Markdown repris tels quels dans le README (un par scénario)."""
    lines = []
    for scenario, title in SCENARIOS.items():
        lines += [f"### {title}", "",
                  "| Utilisateurs | Framework | Requêtes | Moy. (ms) | P50 (ms) | P95 (ms) | P99 (ms) | Débit (req/s) | Erreurs (%) | CPU moy. (%) | Mém. moy. (Mo) |",
                  "|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|"]
        for r in (r for r in results if r["scenario"] == scenario):
            lines.append(f"| {r['users']} | {LABELS[r['api']]} | {r['samples']:,} | {r['avg_ms']:.1f} | {r['p50_ms']} | {r['p95_ms']} | {r['p99_ms']} "
                         f"| {r['throughput']:.1f} | {r['error_pct']:.2f} | {r['cpu_avg']:.1f} | {r['mem_avg']:.0f} |".replace(",", " "))
        lines.append("")
    # Détail des temps moyens par requête du scénario d'écriture
    lines += ["### Écriture : temps moyen par requête (ms)", "",
              "| Utilisateurs | Framework | POST | PUT | DELETE |", "|---:|---|---:|---:|---:|"]
    for r in (r for r in results if r["scenario"] == "write"):
        avg = r["per_label_avg"]
        lines.append(f"| {r['users']} | {LABELS[r['api']]} | {avg.get('POST /api/products', 0):.1f} "
                     f"| {avg.get('PUT /api/products/{id}', 0):.1f} | {avg.get('DELETE /api/products/{id}', 0):.1f} |")
    # Reproductibilité : scénarios mesurés une seconde fois (results/repeat)
    repeats = sorted(glob.glob(f"{REPEAT}/*_*_*.jtl"))
    if repeats:
        lines += ["", "### Reproductibilité : seconde mesure", "",
                  "| Scénario | Débit 1 (req/s) | Débit 2 (req/s) | Écart | Moy. 1 (ms) | Moy. 2 (ms) | P95 1 (ms) | P95 2 (ms) |",
                  "|---|---:|---:|---:|---:|---:|---:|---:|"]
        for path in repeats:
            name = os.path.basename(path)[:-4]
            first, second = jtl_metrics(f"{RAW}/{name}.jtl"), jtl_metrics(path)
            api, scenario, users = name.split("_")
            delta = 100 * (second["throughput"] - first["throughput"]) / first["throughput"]
            lines.append(f"| {LABELS[api]}, {SCENARIOS[scenario].split(' ')[0].lower()}, {users} utilisateurs | {first['throughput']:.1f} | {second['throughput']:.1f} "
                         f"| {delta:+.0f} % | {first['avg_ms']:.1f} | {second['avg_ms']:.1f} | {first['p95_ms']} | {second['p95_ms']} |")
    with open("results/summary.md", "w") as fh:
        fh.write("\n".join(lines) + "\n")


# ── Graphiques (petits multiples, un axe par panneau) ───────────────
def style(ax, title, ylabel):
    ax.set_title(title, loc="left", fontsize=11, color=TEXT, pad=10)
    ax.set_ylabel(ylabel, color=TEXT_2, fontsize=9)
    ax.set_xlabel("Utilisateurs simultanés", color=TEXT_2, fontsize=9)
    ax.grid(axis="y", color=GRID, linewidth=0.8)
    ax.set_axisbelow(True)
    for side in ("top", "right"):
        ax.spines[side].set_visible(False)
    for side in ("left", "bottom"):
        ax.spines[side].set_color("#bdbdbd")
    ax.tick_params(colors=TEXT_2, labelsize=8)


def line_panel(ax, results, scenario, metric, title, ylabel, fmt, limit=None, limit_label=""):
    users = sorted({r["users"] for r in results})
    end_labels = []
    for api in APIS:
        points = [r for r in results if r["api"] == api and r["scenario"] == scenario]
        points.sort(key=lambda r: r["users"])
        xs, ys = [r["users"] for r in points], [r[metric] for r in points]
        ax.plot(xs, ys, color=COLORS[api], linewidth=2, marker="o", markersize=6,
                markeredgecolor="white", markeredgewidth=1.5, label=LABELS[api])
        # Points re-mesurés après préchauffage complet (results/repeat) : marqueur creux de la même couleur
        for users_count in xs:
            repeat_path = f"{REPEAT}/{api}_{scenario}_{users_count}.jtl"
            if os.path.exists(repeat_path) and metric in ("throughput", "avg_ms", "p95_ms"):
                ax.plot([users_count], [jtl_metrics(repeat_path)[metric]], linestyle="none", marker="o", markersize=8,
                        markerfacecolor="white", markeredgecolor=COLORS[api], markeredgewidth=2)
        if xs:
            end_labels.append((f"{LABELS[api]}  {fmt(ys[-1])}", xs[-1], ys[-1]))
    if limit is not None:
        # Limite imposée par docker compose (ex. 50 % = 0,5 CPU), en pointillés discrets
        ax.axhline(limit, color="#9e9e9e", linewidth=1, linestyle=(0, (4, 3)))
        ax.annotate(limit_label, (0, limit), xytext=(4, 4), textcoords="offset points", fontsize=7, color=TEXT_2)
    ax.set_xticks(users)
    ax.set_xlim(0, max(users) * 1.45)
    ax.set_ylim(0, max(ax.get_ylim()[1], (limit or 0) * 1.15))
    style(ax, title, ylabel)
    place_end_labels(ax, end_labels)


def place_end_labels(ax, labels, min_gap_pt=11):
    """Étiquettes directes en bout de ligne, décalées verticalement si elles sont à moins de min_gap_pt."""
    fig = ax.figure
    fig.canvas.draw()  # nécessaire pour convertir données → points d'affichage
    to_pt = 72 / fig.dpi
    items = sorted(((ax.transData.transform((x, y))[1] * to_pt, text, x, y) for text, x, y in labels))
    placed = []
    for y_pt, text, x, y in items:
        target = max(y_pt, placed[-1][0] + min_gap_pt) if placed else y_pt
        placed.append((target, text, x, y, target - y_pt))
    for _, text, x, y, shift in placed:
        ax.annotate(text, (x, y), xytext=(8, shift), textcoords="offset points", va="center", fontsize=8, color=TEXT)


def figure_legend(fig, ax):
    """Légende unique en haut à droite de la figure, alignée avec le titre."""
    handles, labels = ax.get_legend_handles_labels()
    fig.legend(handles, labels, loc="upper right", ncol=3, frameon=False, fontsize=9, bbox_to_anchor=(0.995, 0.995))


def charts(results):
    os.makedirs(CHARTS, exist_ok=True)
    for scenario, title in SCENARIOS.items():
        fig, axes = plt.subplots(1, 3, figsize=(15, 4.4), dpi=150)
        line_panel(axes[0], results, scenario, "throughput", "Débit", "requêtes / s", lambda v: f"{v:.0f}/s")
        line_panel(axes[1], results, scenario, "avg_ms", "Temps de réponse moyen", "ms", lambda v: f"{v:.0f} ms")
        line_panel(axes[2], results, scenario, "p95_ms", "Temps de réponse P95", "ms", lambda v: f"{v:.0f} ms")
        fig.suptitle(f"{title} – 0,5 CPU et 512 Mo par API", x=0.01, ha="left", fontsize=13, color=TEXT)
        figure_legend(fig, axes[0])
        fig.text(0.01, 0.01, "Points pleins : campagne complète. Points creux : même scénario re-mesuré après le préchauffage complet de la JVM.",
                 fontsize=8, color=TEXT_2)
        fig.tight_layout(rect=(0, 0.04, 1, 0.93))
        fig.savefig(f"{CHARTS}/{scenario}.png", facecolor="white")
        plt.close(fig)

    # Ressources pendant la lecture : CPU et mémoire moyens par palier
    fig, axes = plt.subplots(1, 2, figsize=(11, 4.2), dpi=150)
    line_panel(axes[0], results, "read", "cpu_avg", "CPU moyen (lecture)", "% d'un cœur", lambda v: f"{v:.0f} %",
               limit=50, limit_label="limite : 0,5 CPU")
    line_panel(axes[1], results, "read", "mem_avg", "Mémoire moyenne (lecture)", "Mo", lambda v: f"{v:.0f} Mo")
    fig.suptitle("Ressources consommées pendant la lecture", x=0.01, ha="left", fontsize=13, color=TEXT)
    figure_legend(fig, axes[0])
    fig.tight_layout(rect=(0, 0, 1, 0.9))
    fig.savefig(f"{CHARTS}/resources.png", facecolor="white")
    plt.close(fig)


if __name__ == "__main__":
    data = collect()
    write_csv(data)
    write_markdown(data)
    charts(data)
    print(f"{len(data)} mesures agrégées → results/summary.csv, results/summary.md, {CHARTS}/")
