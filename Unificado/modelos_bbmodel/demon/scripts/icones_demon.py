#!/usr/bin/env python3
"""Ícones de habilidade do Demônio (128x128): hell_chains, dark_pact.
Uso:  python3 icones_demon.py [pasta_de_saida]     (padrão: saidas_scripts/demon/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("hell_chains", "demon", seed=30)
def _(i):
    def link(x, y, flat):
        if flat: i.shape(lambda d: d.ellipse([x - 6.5, y - 5, x + 6.5, y + 5], outline=255, fill=0, width=2.6), "gray", "black", rot=0)
        else: i.shape(lambda d: d.line([(x - 4, y + 4), (x + 4, y - 4)], width=3.4), "dgray", "black")
    for x0, y0, sx in ((7, 41, 1), (41, 41, -1)):                      # duas correntes cruzadas saindo do chão
        for n in range(5):
            x, y = x0 + sx * n * 8, y0 - n * 8
            i.shape(lambda d: d.line([(x - 3.6 * sx, y + 3.6), (x + 3.6 * sx, y - 3.6)], width=7), "dgray", "black")
            i.flat(lambda d: d.line([(x - 1.7 * sx, y + 1.7), (x + 1.7 * sx, y - 1.7)], width=2.2), "red" if n % 2 == 0 else "black")
    i.shape(lambda d: d.ellipse([18, 18, 30, 30]), "red", "dred")
    i.flat(lambda d: d.ellipse([22, 22, 26, 26]), "yellow")
    i.shape(lambda d: d.line([(4, 45), (44, 45)], width=1.8), "red", "dred")
    i.dots([(23, 5), (24, 10), (5, 23), (42, 22), (17, 39), (31, 40)], "orange")

@icon("dark_pact", "demon", seed=31)
def _(i):
    i.shape(lambda d: d.line(arcpts(24, 24, 21, 21, 0, 360, 56), width=3.2), "mag", "dpurple")
    i.shape(lambda d: d.line(arcpts(24, 24, 16.5, 16.5, 0, 360, 56), width=1.4), "purple", "dpurple", shade=False)
    for k in range(12):
        a = math.radians(k * 30); i.flat(lambda d, a=a: d.line([(24 + 18.5 * math.cos(a), 24 + 18.5 * math.sin(a)), (24 + 23 * math.cos(a), 24 + 23 * math.sin(a))], width=1.3), "pink")
    pts = [(24 + 16 * math.cos(math.radians(-90 + 144 * k)), 24 + 16 * math.sin(math.radians(-90 + 144 * k))) for k in range(5)]
    i.shape(lambda d: d.line(pts + [pts[0]], width=2.4, joint="curve"), "pink", "mag")
    i.shape(lambda d: almond(d, 24, 25, 9, 6), "red", "dred")
    i.flat(lambda d: lobe(d, 24, 31, 0, 12, 3, .9), "black"); i.flat(lambda d: d.ellipse([20, 22, 23, 25]), "white")
    i.dots([(3, 3), (44, 3), (3, 44), (44, 44)], "pink")
# ===== ANÃO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "demon", "icones"))
