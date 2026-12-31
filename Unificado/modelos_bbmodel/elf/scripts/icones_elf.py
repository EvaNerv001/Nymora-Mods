#!/usr/bin/env python3
"""Ícones de habilidade do Elfo (128x128): forest_blessing, astral_arrows.
Uso:  python3 icones_elf.py [pasta_de_saida]     (padrão: saidas_scripts/elf/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("forest_blessing", "elf", seed=0)
def _(i):
    for a in (0, 60, 120, 180, 240, 300):
        i.shape(lambda d, a=a: lobe(d, 24, 24, a, 20, 10, .65), "green" if a % 120 else "lime", "dgreen")
    i.shape(lambda d: d.ellipse([17, 17, 31, 31]), "lime", "dgreen")
    i.flat(lambda d: [d.rectangle([22, 19, 26, 29]), d.rectangle([19, 22, 29, 26])], "white")
    i.dots([(6, 8), (7, 8), (40, 9), (41, 9), (8, 40), (39, 39)], "white")

@icon("astral_arrows", "elf", seed=1)
def _(i):
    for x, top in ((8, 14), (16, 7), (24, 2), (32, 7), (40, 14)):
        i.shape(lambda d, x=x, top=top: d.rectangle([x - .8, top + 7, x + .8, top + 30]), "tan", "dbrown")
        i.shape(lambda d, x=x, top=top: d.polygon([(x, top), (x + 3.5, top + 8), (x, top + 11), (x - 3.5, top + 8)]), "lime", "dgreen")
        i.shape(lambda d, x=x, top=top: (lobe(d, x, top + 27, 150, 8, 4, .7), lobe(d, x, top + 27, 210, 8, 4, .7)), "green", "dgreen")
    i.dots([(5, 8), (6, 8), (42, 6), (43, 6), (12, 44), (36, 45)], "white")
# ===== HUMANO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "elf", "icones"))
