#!/usr/bin/env python3
"""Ícones de habilidade do Felino (128x128): pounce, night_eyes.
Uso:  python3 icones_feline.py [pasta_de_saida]     (padrão: saidas_scripts/feline/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("pounce", "feline", seed=14)
def _(i):
    for k, (dx, col) in enumerate(((-13, "orange"), (0, "yellow"), (13, "orange"))):
        i.shape(lambda d, dx=dx: ribbon(d, [(10 + dx, 0), (16 + dx, 16), (24 + dx, 33), (27 + dx, 47)], 8, .7), col, "red")
        i.flat(lambda d, dx=dx: [ribbon(d, [(12 + dx, 6), (16 + dx, 16), (22 + dx, 29)], 2, .5)], "white")
    i.shape(lambda d: [d.ellipse([x - 3, y - 3, x + 3, y + 3]) for x, y in ((8, 40), (14, 44), (4, 45))], "gold", "brown")
    i.dots([(40, 6), (41, 6), (42, 40), (5, 8)], "white")

@icon("night_eyes", "feline", seed=15)
def _(i):
    for ox in (-12, 12):
        i.shape(lambda d, ox=ox: almond(d, 24 + ox, 24, 11, 11), "yellow", "orange")
        i.shape(lambda d, ox=ox: d.ellipse([24 + ox - 7, 17, 24 + ox + 7, 31]), "lime", "green")
        i.flat(lambda d, ox=ox: lobe(d, 24 + ox, 35, 0, 22, 4.5, .8), "black")
        i.flat(lambda d, ox=ox: d.ellipse([24 + ox - 6, 18, 24 + ox - 3, 21]), "white")
        i.shape(lambda d, ox=ox: ribbon(d, [(24 + ox - 11, 12), (24 + ox, 8), (24 + ox + 11, 12)], 3, .5), "orange", "red")
    i.dots([(3, 40), (44, 40), (24, 5), (24, 44)], "yellow")
# ===== SLIME =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "feline", "icones"))
