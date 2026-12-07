"""Trace le graphe du nombre de messages échangés selon le nombre de processus.

Usage (depuis la racine du projet) :
    python3 graphe/tracer_graphe.py
Lit resultats.csv (produit par GrapheMessages.java) et écrit graphe/graphe_messages.png
"""
import csv
import os
import sys

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

racine = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
chemin_csv = sys.argv[1] if len(sys.argv) > 1 else os.path.join(racine, "resultats.csv")
sortie = os.path.join(racine, "graphe", "graphe_messages.png")

n, messages, entrees, par_entree = [], [], [], []
with open(chemin_csv, newline="", encoding="utf-8") as f:
    for ligne in csv.DictReader(f):
        n.append(int(ligne["N"]))
        messages.append(int(ligne["messages"]))
        entrees.append(int(ligne["entrees_SC"]))
        par_entree.append(float(ligne["messages_par_entree"]))

BLEU = "#257de0"
TEXTE = "#191919"
TEXTE_2 = "#666666"
GRILLE = "#e6e6e6"

plt.rcParams.update({
    "font.family": "DejaVu Sans",
    "axes.edgecolor": GRILLE,
    "axes.labelcolor": TEXTE_2,
    "xtick.color": TEXTE_2,
    "ytick.color": TEXTE_2,
})

fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(11, 4.6), facecolor="white")


def style(ax):
    ax.set_facecolor("white")
    ax.grid(axis="y", color=GRILLE, linewidth=1)
    ax.set_axisbelow(True)
    for cote in ("top", "right", "left"):
        ax.spines[cote].set_visible(False)
    ax.tick_params(axis="both", length=0)
    ax.set_xticks(n)
    ax.set_xlabel("Nombre de processus (N)")


# --- Graphique 1 : messages totaux ---
style(ax1)
ax1.plot(n, messages, color=BLEU, linewidth=2, marker="o", markersize=8,
         markeredgecolor="white", markeredgewidth=2)
ax1.set_title("Messages échangés en 15 s", loc="left", color=TEXTE, fontsize=12, fontweight="bold")
ax1.set_ylabel("Nombre total de messages")
ax1.set_ylim(0, max(messages) * 1.15)
for x, y in zip(n, messages):
    ax1.annotate(str(y), (x, y), textcoords="offset points", xytext=(0, 10),
                 ha="center", color=TEXTE, fontsize=9)

# --- Graphique 2 : messages par entrée en SC + référence 3N ---
style(ax2)
theorique = [3 * x for x in n]
ax2.plot(n, theorique, color=TEXTE_2, linewidth=2, linestyle=(0, (5, 4)))
ax2.plot(n, par_entree, color=BLEU, linewidth=2, marker="o", markersize=8,
         markeredgecolor="white", markeredgewidth=2)
ax2.set_title("Messages par entrée en section critique", loc="left", color=TEXTE,
              fontsize=12, fontweight="bold")
ax2.set_ylabel("Messages / entrée en SC")
ax2.set_ylim(0, max(max(par_entree), max(theorique)) * 1.15)
ax2.text(n[-1], par_entree[-1] + 2.2, "mesuré", color=BLEU, fontsize=10,
         fontweight="bold", ha="right")
ax2.text(n[-1], 8.5, "- - -  3N théorique\n(REQUEST + REPLY + RELEASE)",
         color=TEXTE_2, fontsize=10, ha="right", va="center")

fig.suptitle("TP3 - Algorithme de Lamport : coût en messages selon N",
             x=0.01, ha="left", color=TEXTE, fontsize=13, fontweight="bold")
fig.tight_layout(rect=(0, 0, 1, 0.94))
fig.savefig(sortie, dpi=160, facecolor="white")
print("Graphe écrit :", sortie)
