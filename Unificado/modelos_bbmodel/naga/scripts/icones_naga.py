#!/usr/bin/env python3
"""Ícones de habilidade do Naga (128x128): venom_spit, coil.
Uso:  python3 icones_naga.py [pasta_de_saida]     (padrão: saidas_scripts/naga/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("venom_spit", "naga", seed=26)
def _(i):
    i.shape(lambda d: blob(d, [(24, 2), (34, 5), (45, 16), (42, 28), (33, 33), (28, 36), (20, 36), (15, 33), (6, 28), (3, 16), (14, 5)]), "green", "dgreen")
    i.shape(lambda d: blob(d, [(24, 8), (31, 12), (33, 22), (30, 31), (24, 34), (18, 31), (15, 22), (17, 12)]), "lime", "green")
    i.flat(lambda d: (almond(d, 19, 20, 3.6, 2.2), almond(d, 29, 20, 3.6, 2.2)), "yellow")
    i.flat(lambda d: (lobe(d, 19, 24, 0, 8, 1.6, .9), lobe(d, 29, 24, 0, 8, 1.6, .9)), "black") if False else None
    i.flat(lambda d: (d.rectangle([18.4, 17.5, 19.6, 22.5]), d.rectangle([28.4, 17.5, 29.6, 22.5])), "black")
    i.shape(lambda d: (lobe(d, 19, 29, 185, 10, 4, .6, curve=.15), lobe(d, 29, 29, 175, 10, 4, .6, curve=-.15)), "white", "gray")
    i.shape(lambda d: [d.ellipse([20.5, 40, 27.5, 47]), lobe(d, 24, 41, 0, 5, 5, .6)], "lime", "dgreen")
    i.shape(lambda d: [d.ellipse([9, 38, 13, 42]), d.ellipse([35, 40, 39, 44])], "green", "dgreen")
    i.dots([(23, 43), (24, 43)], "white")

@icon("coil", "naga", seed=27)
def _(i):
    pts = [(24 + (6 + t * 1.55) * math.cos(math.radians(40 + t * 21)), 28 + (5 + t * 1.15) * math.sin(math.radians(40 + t * 21))) for t in range(17)]
    pts = [(max(3, min(45, x)), y) for x, y in pts]
    i.shape(lambda d: stroke(d, pts[::-1][:-1], 7.5, 5), "green", "dgreen")
    i.shape(lambda d: [ribbon(d, [(24, 28), (24, 20), (27, 12)], 8, .3)], "lime", "dgreen") if False else None
    for k, (x, y) in enumerate(pts[::-1][2:-2:2]):
        i.flat(lambda d, x=x, y=y: d.polygon([(x, y - 2), (x + 1.8, y), (x, y + 2), (x - 1.8, y)]), "lime" if k % 2 else "dgreen")
    i.shape(lambda d: blob(d, [(24, 2), (33, 5), (37, 12), (31, 18), (22, 18), (16, 12), (17, 6)]), "lime", "green")
    i.flat(lambda d: (almond(d, 21, 10, 2.2, 1.6), almond(d, 30, 10, 2.2, 1.6)), "yellow")
    i.flat(lambda d: [ribbon(d, [(26, 18), (26, 23), (24, 27)], 1.3, .4), ribbon(d, [(26, 23), (28, 27)], 1.2, .4)], "red")
# ===== SÁTIRO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "naga", "icones"))
