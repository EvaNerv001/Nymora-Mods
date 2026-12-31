#!/usr/bin/env python3
"""Ícones de habilidade do Anão (128x128): forge_strike, stone_skin.
Uso:  python3 icones_dwarf.py [pasta_de_saida]     (padrão: saidas_scripts/dwarf/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("forge_strike", "dwarf", seed=32)
def _(i):
    i.shape(lambda d: blob(d, [(1, 29), (30, 28), (47, 31), (36, 35), (32, 37), (33, 42), (38, 47), (10, 47), (15, 42), (16, 37), (8, 35)]), "gray", "dgray")
    i.shape(lambda d: blob(d, [(3, 29), (20, 28), (36, 28), (45, 30), (36, 34), (8, 34)]), "steel", "gray")
    kw = dict(rot=-35, ox=2, oy=-1)
    i.shape(lambda d: d.rectangle([22.5, 10, 25.5, 40]), "brown", "dbrown", **kw)
    i.shape(lambda d: blob(d, [(11, 1), (36, 1), (38, 4), (38, 9), (36, 12), (11, 12), (9, 9), (9, 4)]), "steel", "dgray", **kw)
    i.flat(lambda d: d.rectangle([13, 3, 34, 4.6]), "white", **kw)
    i.shape(lambda d: [d.rectangle([21, 12, 27, 14.5])], "gold", "brown", **kw)
    for x, y, a in ((7, 22, -60), (40, 16, 50), (14, 10, -30), (44, 26, 80), (3, 14, -90)):
        i.shape(lambda d, x=x, y=y, a=a: lobe(d, x, y, a, 8, 3.2, .8), "yellow", "orange")
    i.dots([(2, 6), (46, 8), (30, 22), (10, 26)], "yellow")

@icon("stone_skin", "dwarf", seed=33)
def _(i):
    i.shape(lambda d: blob(d, [(11, 7), (28, 2), (42, 11), (46, 28), (38, 43), (22, 47), (7, 38), (2, 22)]), "gray", "dgray")
    i.shape(lambda d: d.polygon([(11, 7), (28, 2), (24, 17), (13, 20), (4, 18)]), "white", "gray")
    i.shape(lambda d: d.polygon([(28, 2), (42, 11), (44, 22), (30, 20), (24, 17)]), "steel", "gray")
    i.shape(lambda d: d.polygon([(24, 17), (30, 20), (28, 34), (14, 36), (13, 20)]), "gray", "dgray")
    i.shape(lambda d: d.polygon([(30, 20), (44, 22), (38, 43), (28, 34)]), "dgray", "black")
    i.shape(lambda d: d.polygon([(14, 36), (28, 34), (38, 43), (22, 47), (8, 40)]), "dgray", "black")
    i.flat(lambda d: [ribbon(d, [(24, 17), (27, 24), (22, 30), (28, 34), (25, 41)], 2.4, .3, ), ribbon(d, [(14, 28), (20, 31)], 2, .5)], "orange")
    i.flat(lambda d: [ribbon(d, [(24, 18), (27, 24), (22, 30)], 1, .3)], "yellow")
    i.dots([(5, 8), (6, 8), (40, 6), (44, 40)], "white")

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "dwarf", "icones"))
