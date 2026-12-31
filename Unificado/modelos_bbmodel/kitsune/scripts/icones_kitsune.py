#!/usr/bin/env python3
"""Ícones de habilidade do Kitsune (128x128): foxfire, illusion.
Uso:  python3 icones_kitsune.py [pasta_de_saida]     (padrão: saidas_scripts/kitsune/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("foxfire", "kitsune", seed=4)
def _(i):
    i.shape(lambda d: flm(d, 24, 46, 1.0, .98, 4), "orange", "red")
    i.shape(lambda d: flm(d, 24, 44, .62, .72, 3), "yellow", "orange")
    i.shape(lambda d: flm(d, 24, 42, .3, .42, 2), "white", "cream")
    i.shape(lambda d: flm(d, 8, 36, .35, .5, -5), "cyan", "dblue"); i.shape(lambda d: flm(d, 41, 30, .32, .45, 5), "cyan", "dblue")
    i.shape(lambda d: flm(d, 38, 44, .2, .3, 2), "lblue", "blue")

@icon("illusion", "kitsune", seed=5)
def _(i):
    i.shape(lambda d: almond(d, 24, 24, 22, 14), "cream", "tan")
    i.shape(lambda d: d.ellipse([13, 11, 35, 37]), "purple", "dpurple")
    i.shape(lambda d: d.ellipse([17, 15, 31, 33]), "mag", "dpurple")
    i.flat(lambda d: lobe(d, 24, 36, 0, 24, 6, .8), "black")
    i.flat(lambda d: d.ellipse([16, 14, 22, 20]), "white")
    i.shape(lambda d: [ribbon(d, [(3, 22), (14, 8), (24, 4), (34, 8), (45, 22)], 3.5, .5)], "orange", "red")
    for a in (-60, -30, 0, 30, 60): i.shape(lambda d, a=a: lobe(d, 24 + a * .15, 4, a, 6, 2, .9), "yellow", "orange")
    i.dots([(5, 40), (6, 40), (41, 40), (42, 40), (24, 45)], "yellow")
# ===== DRACONIANO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "kitsune", "icones"))
