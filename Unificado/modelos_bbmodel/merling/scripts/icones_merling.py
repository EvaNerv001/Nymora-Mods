#!/usr/bin/env python3
"""Ícones de habilidade do Tritão (128x128): tidal_wave, aqua_breath.
Uso:  python3 icones_merling.py [pasta_de_saida]     (padrão: saidas_scripts/merling/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("tidal_wave", "merling", seed=24)
def _(i):
    i.shape(lambda d: blob(d, [(0, 47), (0, 34), (6, 22), (16, 11), (29, 4), (41, 6), (46, 14), (40, 20), (33, 16), (26, 18), (24, 25), (30, 32), (40, 35), (47, 33), (47, 47)]), "cyan", "dblue")
    i.shape(lambda d: blob(d, [(8, 24), (16, 13), (28, 7), (38, 8), (30, 11), (21, 16), (14, 27)]), "white", "lblue")
    i.shape(lambda d: blob(d, [(0, 47), (0, 40), (12, 35), (26, 41), (40, 36), (47, 40), (47, 47)]), "blue", "dblue")
    i.shape(lambda d: [d.ellipse([x - r, y - r, x + r, y + r]) for x, y, r in ((42, 6, 2.4), (45, 13, 1.6), (36, 3, 1.8), (30, 1, 1.2))], "white", "lblue")
    i.flat(lambda d: [ribbon(d, [(4, 38), (12, 36), (20, 39)], 2, .5), ribbon(d, [(28, 42), (36, 40), (44, 43)], 2, .5)], "lblue")

@icon("aqua_breath", "merling", seed=25)
def _(i):
    for x, y, r in ((22, 30, 13), (11, 12, 7), (33, 11, 6), (41, 27, 4.5), (7, 38, 4), (23, 7, 3.2), (42, 42, 3)):
        i.shape(lambda d, x=x, y=y, r=r: d.ellipse([x - r, y - r, x + r, y + r]), "lblue", "blue")
        i.flat(lambda d, x=x, y=y, r=r: d.ellipse([x - r + 1.8, y - r + 1.8, x + r - 1.8, y + r - 1.8]), mix(c("blue"), K, .6))
        i.flat(lambda d, x=x, y=y, r=r: d.line(arcpts(x, y, r * .72, r * .72, 200, 270, 8), width=max(1, r * .22)), "white")
        i.flat(lambda d, x=x, y=y, r=r: d.ellipse([x + r * .3, y + r * .3, x + r * .55, y + r * .55]), "cyan")
# ===== NAGA =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "merling", "icones"))
