#!/usr/bin/env python3
"""Ícones de habilidade do Oni (128x128): ground_smash, oni_mask.
Uso:  python3 icones_oni.py [pasta_de_saida]     (padrão: saidas_scripts/oni/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("ground_smash", "oni", seed=10)
def _(i):
    kw = dict(rot=-22, oy=-5, ox=2)
    i.shape(lambda d: d.rectangle([22, 20, 26, 47]), "brown", "dbrown", **kw)
    i.flat(lambda d: [d.line([(21, y), (27, y + 3)], width=1.4) for y in (26, 33, 40)], "dbrown", **kw)
    i.shape(lambda d: blob(d, [(11, 3), (24, 0), (37, 3), (39, 14), (33, 25), (24, 27), (15, 25), (9, 14)]), "gray", "dgray", **kw)
    i.shape(lambda d: [lobe(d, x, y, a, 7, 4.5, .6) for x, y, a in ((10, 7, -60), (38, 7, 60), (8, 16, -85), (40, 16, 85), (14, 24, -125), (34, 24, 125), (24, 1, 0), (17, 2, -25), (31, 2, 25))], "bone", "gray", **kw)
    i.shape(lambda d: blob(d, [(0, 40), (10, 35), (18, 40), (28, 34), (38, 39), (47, 36), (47, 47), (0, 47)]), "brown", "dbrown")
    i.flat(lambda d: [ribbon(d, [(24, 40), (17, 44), (14, 47)], 2.4, .4), ribbon(d, [(26, 40), (34, 43), (36, 47)], 2.4, .4), ribbon(d, [(24, 40), (24, 44), (27, 47)], 2, .4)], "orange")
    i.shape(lambda d: [d.polygon([(3, 30), (9, 22), (13, 31)]), d.polygon([(36, 29), (43, 19), (46, 30)]), d.polygon([(2, 20), (6, 15), (8, 21)])], "red", "dred")
    i.shape(lambda d: star4(d, 31, 38, 7, .3), "yellow", "orange")

@icon("oni_mask", "oni", seed=11)
def _(i):
    i.shape(lambda d: (lobe(d, 12, 12, -30, 14, 8, .7, curve=-.25), lobe(d, 36, 12, 30, 14, 8, .7, curve=.25)), "bone", "gray")
    i.shape(lambda d: blob(d, [(24, 6), (36, 8), (43, 16), (42, 30), (34, 43), (24, 46), (14, 43), (6, 30), (5, 16), (12, 8)]), "red", "dred")
    i.shape(lambda d: [ribbon(d, [(9, 14), (17, 18), (22, 17)], 4, .5), ribbon(d, [(39, 14), (31, 18), (26, 17)], 4, .5)], "dred", "black")
    i.flat(lambda d: (almond(d, 15.5, 22, 6, 3), almond(d, 32.5, 22, 6, 3)), "yellow")
    i.flat(lambda d: (d.rectangle([15, 20, 17, 24]), d.rectangle([31, 20, 33, 24])), "black")
    i.flat(lambda d: blob(d, [(12, 34), (24, 32), (36, 34), (33, 42), (24, 44), (15, 42)]), "black")
    i.shape(lambda d: (teeth(d, 33, (16, 21, 27, 32), 5, 4), lobe(d, 15, 43, -10, 9, 4.5, .6), lobe(d, 33, 43, 10, 9, 4.5, .6)), "white", "gray")
    i.shape(lambda d: [lobe(d, 24, 26, 0, 5, 4, .8)], "dred", "black")
    i.dots([(23, 8), (24, 8), (24, 9)], "gold")
# ===== ORC =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "oni", "icones"))
