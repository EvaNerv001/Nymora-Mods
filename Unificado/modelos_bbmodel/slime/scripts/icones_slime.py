#!/usr/bin/env python3
"""Ícones de habilidade do Slime (128x128): split, bounce.
Uso:  python3 icones_slime.py [pasta_de_saida]     (padrão: saidas_scripts/slime/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("split", "slime", seed=16)
def _(i):
    i.shape(lambda d: blob(d, [(3, 36), (5, 26), (13, 19), (21, 25), (24, 35), (21, 43), (12, 46), (5, 43)]), "lime", "dgreen")
    i.shape(lambda d: blob(d, [(22, 24), (24, 13), (32, 6), (41, 11), (45, 22), (42, 31), (33, 33), (26, 30)]), "green", "dgreen")
    i.shape(lambda d: ribbon(d, [(23, 24), (24, 31), (23, 38)], 6, .5), "green", "dgreen")
    i.flat(lambda d: (d.ellipse([7, 29, 10, 34]), d.ellipse([15, 29, 18, 34]), d.ellipse([29, 15, 32, 20]), d.ellipse([37, 15, 40, 20])), "black")
    i.flat(lambda d: (d.ellipse([7.5, 29.5, 9, 31]), d.ellipse([15.5, 29.5, 17, 31]), d.ellipse([29.5, 15.5, 31, 17]), d.ellipse([37.5, 15.5, 39, 17])), "white")
    i.flat(lambda d: (blob(d, [(8, 12), (11, 9), (13, 12), (10, 14)]), blob(d, [(31, 7), (35, 6), (36, 9), (32, 10)])), "white") if False else None
    i.flat(lambda d: (d.ellipse([7, 22, 11, 25]), d.ellipse([33, 9, 37, 12])), "white")
    i.shape(lambda d: (lobe(d, 30, 46, 180, 0.1, 0.1) if False else d.ellipse([29, 40, 33, 44])), "lime", "green")

@icon("bounce", "slime", seed=17)
def _(i):
    i.shape(lambda d: ribbon(d, [(10, 6), (24, 3), (38, 6)], 4, .5), "yellow", "orange") if False else None
    i.shape(lambda d: blob(d, [(2, 40), (4, 31), (12, 25), (24, 22), (36, 25), (44, 31), (46, 40), (38, 45), (24, 46), (10, 45)]), "lime", "dgreen")
    i.flat(lambda d: (d.ellipse([13, 30, 18, 36]), d.ellipse([30, 30, 35, 36])), "black")
    i.flat(lambda d: (d.ellipse([14, 31, 16.5, 33.5]), d.ellipse([31, 31, 33.5, 33.5]), d.ellipse([10, 26, 15, 28.5])), "white")
    i.flat(lambda d: ribbon(d, [(20, 38), (24, 40), (28, 38)], 3, .5), "dgreen")
    i.shape(lambda d: d.polygon(cr([(24, 1), (32, 10), (27, 10), (27, 17), (21, 17), (21, 10), (16, 10)], True, 4)), "yellow", "orange")
    i.shape(lambda d: [ribbon(d, [(8, 22), (6, 14), (10, 8)], 3, .5), ribbon(d, [(40, 22), (42, 14), (38, 8)], 3, .5)], "lime", "green")
# ===== UNICÓRNIO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "slime", "icones"))
