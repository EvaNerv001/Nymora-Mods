#!/usr/bin/env python3
"""Ícones de habilidade do Vampiro (128x128): blood_drain, bat_form.
Uso:  python3 icones_vampire.py [pasta_de_saida]     (padrão: saidas_scripts/vampire/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("blood_drain", "vampire", seed=22)
def _(i):
    i.shape(lambda d: blob(d, [(1, 0), (47, 0), (47, 6), (40, 12), (31, 8), (24, 13), (17, 8), (8, 12), (1, 6)]), "red", "dred")
    i.shape(lambda d: (lobe(d, 12, 8, 175, 26, 8, .6, curve=.08), lobe(d, 36, 8, 185, 26, 8, .6, curve=-.08)), "white", "gray")
    i.shape(lambda d: [lobe(d, 24, 21, 0, 11, 8, .7), d.ellipse([15, 29, 33, 47])], "red", "dred")
    i.flat(lambda d: blob(d, [(19, 35), (21, 32), (23, 35), (21, 38)]), "pink")
    i.shape(lambda d: [ribbon(d, [(12, 30), (12, 38), (11, 43)], 4, .4), ribbon(d, [(37, 32), (38, 40), (37, 45)], 4, .4)], "red", "dred")
    i.dots([(5, 20), (6, 20), (42, 18), (43, 18)], "white")

@icon("bat_form", "vampire", seed=23)
def _(i):
    wR = [(27, 20), (33, 9), (46, 4), (42, 14), (47, 23), (40, 22), (38, 33), (31, 26), (27, 30)]
    for P in (wR, mir(wR)):
        i.shape(lambda d, P=P: blob(d, P), "purple", "dpurple")
        i.flat(lambda d, P=P: [d.line([P[0], P[2]], width=1), d.line([P[0], P[4]], width=1), d.line([P[0], P[6]], width=1)], "dpurple")
    i.shape(lambda d: (lobe(d, 19, 14, -8, 10, 7, .7), lobe(d, 29, 14, 8, 10, 7, .7), blob(d, [(24, 12), (31, 18), (30, 32), (24, 38), (18, 32), (17, 18)])), "purple", "dpurple")
    i.flat(lambda d: (almond(d, 21, 22, 2.8, 1.8), almond(d, 27, 22, 2.8, 1.8)), "red")
    i.flat(lambda d: (d.polygon([(21, 28), (23, 28), (22, 32)]), d.polygon([(25, 28), (27, 28), (26, 32)])), "white")
# ===== MERLING =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "vampire", "icones"))
