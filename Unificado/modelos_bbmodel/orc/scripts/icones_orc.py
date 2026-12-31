#!/usr/bin/env python3
"""Ícones de habilidade do Orc (128x128): cleave, war_cry.
Uso:  python3 icones_orc.py [pasta_de_saida]     (padrão: saidas_scripts/orc/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("cleave", "orc", seed=12)
def _(i):
    i.shape(lambda d: ribbon(d, [(6, 8), (16, 36), (30, 44), (44, 40)], 7, .4), "lime", "dgreen")
    kw = dict(rot=-38, ox=-1)
    i.shape(lambda d: d.rectangle([22.5, 10, 25.5, 47]), "brown", "dbrown", **kw)
    i.flat(lambda d: [d.line([(22, y), (26, y + 3)], width=1.2) for y in (36, 41)], "dbrown", **kw)
    i.shape(lambda d: blob(d, [(26, 4), (36, 0), (45, 6), (47, 17), (43, 28), (34, 33), (26, 30), (29, 22), (30, 13)]), "steel", "dgray", **kw)
    i.flat(lambda d: blob(d, [(33, 4), (41, 5), (44, 12), (38, 8)]), "white", **kw)
    i.shape(lambda d: lobe(d, 24, 12, 0, 8, 5, .6), "gray", "dgray", **kw)
    i.dots([(40, 40), (41, 40), (5, 6)], "white")

@icon("war_cry", "orc", seed=13)
def _(i):
    for s in (-1, 1):
        i.shape(lambda d, s=s: [ribbon(d, [(24 + s * 21, 12), (24 + s * 26, 22), (24 + s * 21, 32)], 4, .5), ribbon(d, [(24 + s * 17, 17), (24 + s * 21, 22), (24 + s * 17, 28)], 3, .5)], "yellow", "orange")
    i.shape(lambda d: blob(d, [(24, 4), (34, 6), (41, 14), (41, 28), (36, 40), (24, 46), (12, 40), (7, 28), (7, 14), (14, 6)]), "green", "dgreen")
    i.shape(lambda d: [ribbon(d, [(10, 15), (17, 19), (22, 18)], 4.5, .5), ribbon(d, [(38, 15), (31, 19), (26, 18)], 4.5, .5)], "dgreen", "black")
    i.flat(lambda d: (almond(d, 16, 22, 4.5, 2.5), almond(d, 32, 22, 4.5, 2.5)), "yellow")
    i.flat(lambda d: (d.ellipse([15, 21, 18, 24]), d.ellipse([30, 21, 33, 24])), "red")
    i.flat(lambda d: blob(d, [(13, 31), (24, 28), (35, 31), (32, 42), (24, 45), (16, 42)]), "dred")
    i.flat(lambda d: blob(d, [(18, 39), (24, 36), (30, 39), (28, 43), (20, 43)]), "red")
    i.shape(lambda d: (teeth(d, 30, (17, 22, 26, 31), 4, 3.6), lobe(d, 13, 43, -5, 12, 5, .6), lobe(d, 35, 43, 5, 12, 5, .6)), "white", "gray")
# ===== FELINO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "orc", "icones"))
