#!/usr/bin/env python3
"""Ícones de habilidade do Unicórnio (128x128): horn_charge, healing_light.
Uso:  python3 icones_unicorn.py [pasta_de_saida]     (padrão: saidas_scripts/unicorn/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("horn_charge", "unicorn", seed=18)
def _(i):
    for y, x0, x1 in ((28, 0, 15), (34, 3, 18), (40, 0, 13), (22, 5, 13)): i.flat(lambda d, y=y, x0=x0, x1=x1: lobe(d, x0, y, 90, x1 - x0, 2.6, .8), "lblue")
    i.shape(lambda d: [lobe(d, 24, 44, a, 15, 9, .7, curve=c) for a, c in ((-52, .1), (-24, .1), (22, -.1), (50, -.1))], "pink", "mag", rot=-45)
    i.shape(lambda d: d.polygon([(15, 44), (33, 44), (24, 0)]), "white", "purple", rot=-45)
    i.flat(lambda d: [d.line([(14 + k * 1.2, 40 - k * 8), (34 - k * 1.2, 33 - k * 8)], width=2.4) for k in range(4)], "pink", rot=-45)
    i.shape(lambda d: d.ellipse([20, 40, 28, 47]), "gold", "brown", rot=-45)
    i.shape(lambda d: star4(d, 40, 8, 6, .3), "white", "lblue"); i.dots([(44, 22), (32, 3), (8, 12)], "white")

@icon("healing_light", "unicorn", seed=19)
def _(i):
    i.shape(lambda d: [ribbon(d, arcpts(24, 24, 21, 21, 0, 360, 12), 3, .5) if False else d.line(arcpts(24, 24, 21, 21, 0, 360, 48), width=1.8)], "lblue", "blue", shade=False)
    i.shape(lambda d: (d.polygon(cr([(3, 17), (16, 20), (32, 20), (45, 17), (47, 24), (45, 31), (32, 28), (16, 28), (3, 31), (1, 24)], True, 4)), d.polygon(cr([(17, 3), (20, 16), (28, 16), (31, 3), (24, 1)], True, 4)), d.polygon(cr([(17, 45), (20, 32), (28, 32), (31, 45), (24, 47)], True, 4))), "white", "purple")
    i.shape(lambda d: (d.rectangle([20, 6, 28, 42]), d.rectangle([6, 20, 42, 28])), "pink", "mag")
    i.shape(lambda d: d.ellipse([17.5, 17.5, 30.5, 30.5]), "yellow", "orange")
    i.flat(lambda d: d.ellipse([21, 20, 25, 24]), "white")
    i.shape(lambda d: star4(d, 39, 9, 6, .3), "white", "lblue"); i.shape(lambda d: star4(d, 9, 39, 5, .3), "white", "lblue")
# ===== CELESTIAL =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "unicorn", "icones"))
