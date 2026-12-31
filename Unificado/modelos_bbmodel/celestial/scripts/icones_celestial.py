#!/usr/bin/env python3
"""Ícones de habilidade do Celestial (128x128): radiance, ascend.
Uso:  python3 icones_celestial.py [pasta_de_saida]     (padrão: saidas_scripts/celestial/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("radiance", "celestial", seed=20)
def _(i):
    for k in range(16):
        a = k * 22.5; L = 22 if k % 2 == 0 else 15
        i.shape(lambda d, a=a, L=L: lobe(d, 24 + 9 * math.sin(math.radians(a)), 24 - 9 * math.cos(math.radians(a)), a, L - 9 + 2, 6.5 if L > 20 else 5, .75), "yellow", "orange")
    i.shape(lambda d: d.line(arcpts(24, 24, 15, 15, 0, 360, 48), width=2.2), "gold", "brown")
    i.shape(lambda d: d.ellipse([10, 10, 38, 38]), "white", "gold")
    i.shape(lambda d: d.ellipse([15, 15, 33, 33]), "cream", "yellow")
    i.flat(lambda d: d.ellipse([17, 16, 23, 22]), "white")

@icon("ascend", "celestial", seed=21)
def _(i):
    i.shape(lambda d: [ribbon(d, [(24, 47), (24, 20)], 9, .5)], "yellow", "gold")
    for s in (0, 1):
        f = (lambda x: x) if s == 0 else (lambda x: 48 - x)
        for k in range(6):
            a = -30 - k * 17; l = 25 - k * 2.4
            i.shape(lambda d, a=a, l=l, k=k, s=s: lobe(d, 24, 30 + k * 2.4, (a if s == 0 else -a), l, 9, .7, curve=(.12 if s == 0 else -.12)), "white" if k % 2 == 0 else "lblue", "blue")
    i.shape(lambda d: d.polygon(cr([(24, 12), (31, 24), (26, 24), (26, 40), (22, 40), (22, 24), (17, 24)], True, 4)), "yellow", "gold")
    i.shape(lambda d: d.line(arcpts(24, 6, 11, 4, 0, 360, 40), width=3), "yellow", "orange", shade=False)
    i.dots([(5, 6), (6, 6), (42, 6), (43, 6), (24, 46)], "white")
# ===== VAMPIRO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "celestial", "icones"))
