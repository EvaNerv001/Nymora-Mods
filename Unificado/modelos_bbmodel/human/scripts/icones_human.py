#!/usr/bin/env python3
"""Ícones de habilidade do Humano (128x128): heroic_strike, second_wind.
Uso:  python3 icones_human.py [pasta_de_saida]     (padrão: saidas_scripts/human/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("heroic_strike", "human", seed=2)
def _(i):
    i.shape(lambda d: crescent(d, 8, 40, 36, -88, -2, 9), "white", "gold")
    i.shape(lambda d: crescent(d, 8, 40, 30, -80, -14, 4), "cream", "yellow")
    sword2(i, -40, ox=1)
    i.shape(lambda d: star4(d, 40, 9, 6, .3), "white", "yellow"); i.shape(lambda d: star4(d, 8, 12, 4, .3), "white", "yellow")

@icon("second_wind", "human", seed=3)
def _(i):
    for pts, w in (([(2, 10), (14, 7), (28, 8), (38, 6), (44, 11), (40, 16), (35, 13)], 5), ([(2, 40), (12, 43), (28, 42), (38, 44), (44, 39), (40, 34), (35, 37)], 5), ([(2, 25), (8, 21), (12, 26)], 4), ([(46, 25), (40, 21), (36, 26)], 4)):
        i.shape(lambda d, pts=pts, w=w: ribbon(d, pts, w, .5), "white", "blue")
    i.shape(lambda d: blob(d, [(24, 39), (14, 31), (10, 23), (11, 16), (17, 13), (22, 16), (24, 19), (26, 16), (31, 13), (37, 16), (38, 23), (34, 31)]), "red", "dred")
    i.flat(lambda d: blob(d, [(15, 18), (18, 16), (20, 19), (17, 21)]), "pink")
# ===== KITSUNE =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "human", "icones"))
