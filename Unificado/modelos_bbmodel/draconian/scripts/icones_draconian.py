#!/usr/bin/env python3
"""Ícones de habilidade do Draconato (128x128): dragon_breath, scale_armor.
Uso:  python3 icones_draconian.py [pasta_de_saida]     (padrão: saidas_scripts/draconian/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("dragon_breath", "draconian", seed=6)
def _(i):
    i.shape(lambda d: flm(d, 24, 36, .85, .7), "red", "dred", rot=-90)
    i.shape(lambda d: flm(d, 24, 36, .58, .55), "orange", "red", rot=-90)
    i.shape(lambda d: flm(d, 24, 35, .32, .38), "yellow", "orange", rot=-90)
    i.shape(lambda d: lobe(d, 6, 15, -35, 12, 5, .7, curve=-.3), "bone", "gray")
    i.shape(lambda d: blob(d, [(0, 14), (7, 10), (15, 14), (15, 22), (7, 22), (0, 21)]), "dred", "black") if False else None
    i.shape(lambda d: blob(d, [(1, 13), (8, 9), (16, 13), (17, 21), (8, 22), (1, 20)]), "red", "dred")
    i.shape(lambda d: blob(d, [(2, 27), (16, 24), (17, 29), (9, 33), (3, 32)]), "red", "dred")
    i.flat(lambda d: (teeth(d, 22, (5, 10, 15), 3), teeth(d, 27, (6, 11, 15), 3, up=True)), "white")
    i.flat(lambda d: d.ellipse([8, 13, 11, 16]), "yellow")
    i.dots([(40, 6), (41, 6), (44, 38), (30, 4), (36, 40)], "yellow")

@icon("scale_armor", "draconian", seed=7)
def _(i):
    sh = [(24, 2), (33, 5), (43, 6), (42, 22), (35, 36), (24, 46), (13, 36), (6, 22), (5, 6), (15, 5)]
    i.shape(lambda d: blob(d, sh), "red", "dred")
    for r, y in enumerate(range(8, 46, 6)):
        for x in range(4 + (r % 2) * 4, 48, 8):
            i.shape(lambda d, x=x, y=y, r=r: d.ellipse([x - 4.5, y - 4.5, x + 4.5, y + 4.5]), "orange" if r % 2 else "red", "dred")
    m = Image.new("L", (N, N), 0); ImageDraw.Draw(m).polygon([(x * SC, y * SC) for x, y in cr(sh)], fill=255)
    i.sub.putalpha(ImageChops.multiply(i.sub.split()[3], m))
    i.shape(lambda d: [d.line(cr(sh) + [cr(sh)[0]], width=3, joint="curve")], "gold", "brown")
    i.shape(lambda d: blob(d, [(24, 12), (31, 20), (24, 36), (17, 20)]), "yellow", "orange")
    i.flat(lambda d: blob(d, [(24, 16), (27, 21), (24, 29), (21, 21)]), "cream")
# ===== FADA =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "draconian", "icones"))
