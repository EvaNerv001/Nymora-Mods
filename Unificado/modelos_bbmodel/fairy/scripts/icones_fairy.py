#!/usr/bin/env python3
"""Ícones de habilidade do Fada (128x128): pixie_dust, flutter.
Uso:  python3 icones_fairy.py [pasta_de_saida]     (padrão: saidas_scripts/fairy/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("pixie_dust", "fairy", seed=8)
def _(i):
    i.shape(lambda d: stroke(d, [(5, 44), (25, 24)], 3.2), "brown", "dbrown")
    i.shape(lambda d: star4(d, 30, 19, 17, .2), "white", "pink")
    i.shape(lambda d: star4(d, 30, 19, 9, .4), "yellow", "orange")
    i.shape(lambda d: star4(d, 8, 12, 6, .3), "cyan", "blue"); i.shape(lambda d: star4(d, 41, 40, 6, .3), "pink", "mag"); i.shape(lambda d: star4(d, 14, 33, 4, .3), "lime", "green")
    i.dots([(18, 40), (22, 44), (28, 40), (34, 34), (38, 30), (44, 12), (10, 24), (3, 30), (20, 6), (44, 46)], "white")

@icon("flutter", "fairy", seed=9)
def _(i):
    up = [(23, 24), (16, 10), (7, 2), (2, 9), (3, 19), (10, 27)]; lo = [(23, 26), (11, 29), (6, 38), (11, 46), (19, 40), (23, 32)]
    for P, col, lo_c in ((up, "pink", "mag"), (lo, "cyan", "blue")):
        i.shape(lambda d, P=P: blob(d, P), col, lo_c); i.shape(lambda d, P=P: blob(d, mir(P)), col, lo_c)
    for P in (up, mir(up)):
        i.flat(lambda d, P=P: [d.line([(P[0][0], 24), (P[2][0], P[2][1] + 3)], width=.8), d.line([(P[0][0], 25), (P[4][0] + (2 if P is up else -2), P[4][1])], width=.8)], "white")
    i.flat(lambda d: (d.ellipse([6, 8, 11, 13]), d.ellipse([37, 8, 42, 13]), d.ellipse([10, 36, 14, 40]), d.ellipse([34, 36, 38, 40])), "white")
    i.shape(lambda d: blob(d, [(24, 14), (27, 24), (26, 38), (24, 44), (22, 38), (21, 24)]), "purple", "dpurple")
    i.shape(lambda d: d.ellipse([20.5, 8, 27.5, 15]), "cream", "tan")
    i.shape(lambda d: [ribbon(d, [(23, 9), (19, 3), (15, 2)], 1.6, .3), ribbon(d, [(25, 9), (29, 3), (33, 2)], 1.6, .3)], "white", "white", shade=False)
# ===== ONI =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "fairy", "icones"))
