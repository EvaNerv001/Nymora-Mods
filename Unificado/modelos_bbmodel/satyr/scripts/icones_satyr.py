#!/usr/bin/env python3
"""Ícones de habilidade do Sátiro (128x128): headbutt, pan_flute.
Uso:  python3 icones_satyr.py [pasta_de_saida]     (padrão: saidas_scripts/satyr/icones/ na raiz do projeto, FORA de modelos_bbmodel de propósito: o jogo lê todo .png dessa pasta)
ATENÇÃO: por segurança NÃO grava em src/main/resources/.../textures/skill. Os ícones que estão hoje no mod não foram gerados por este script
(a arte é outra): para trocar um ícone do jogo, copie o PNG gerado para essa pasta de propósito."""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "..", "..", "tools"))      # tools/icones_base.py (paleta, classe Ico e helpers)
from icones_base import *

@icon("headbutt", "satyr", seed=28)
def _(i):
    i.shape(lambda d: star4(d, 24, 24, 24, .32), "yellow", "orange")
    i.shape(lambda d: (stroke(d, [(14, 18), (7, 12), (6, 5), (12, 1)], 7, 2.5), stroke(d, [(34, 18), (41, 12), (42, 5), (36, 1)], 7, 2.5)), "bone", "gray")
    i.flat(lambda d: [d.line([(5 + k, 11 - k * 2.5), (10 + k, 12 - k * 2.5)], width=.9) for k in range(2)], "gray")
    i.shape(lambda d: (lobe(d, 12, 26, -80, 10, 6, .7), lobe(d, 36, 26, 80, 10, 6, .7)), "tan", "brown")
    i.shape(lambda d: blob(d, [(24, 10), (34, 13), (37, 24), (33, 36), (28, 43), (24, 46), (20, 43), (15, 36), (11, 24), (14, 13)]), "tan", "brown")
    i.shape(lambda d: [ribbon(d, [(12, 24), (24, 36)], 0.1, .5)] if False else lobe(d, 24, 46, 180, 0.1, .1), "brown", "dbrown") if False else None
    i.flat(lambda d: (d.ellipse([14.5, 22, 19.5, 27]), d.ellipse([28.5, 22, 33.5, 27])), "black")
    i.flat(lambda d: (d.ellipse([15.5, 22.5, 17, 24]), d.ellipse([29.5, 22.5, 31, 24])), "white")
    i.shape(lambda d: [ribbon(d, [(14, 19), (19, 21), (22, 19)], 3, .5), ribbon(d, [(34, 19), (29, 21), (26, 19)], 3, .5)], "dbrown", "black")
    i.shape(lambda d: blob(d, [(20, 35), (28, 35), (27, 41), (24, 43), (21, 41)]), "pink", "dred")
    i.flat(lambda d: (d.ellipse([22, 36, 23.4, 38]), d.ellipse([24.8, 36, 26.2, 38])), "dred")
    i.shape(lambda d: lobe(d, 24, 44, 180, 7, 7, .7), "dbrown", "black") if False else None

@icon("pan_flute", "satyr", seed=29)
def _(i):
    hs = (28, 33, 38, 43, 47)
    for k, hh in enumerate(hs):
        x = 3 + k * 8.4; top = 47 - hh + 3
        i.shape(lambda d, x=x, top=top: d.polygon(cr([(x, top + 2), (x + 3.5, top - .5), (x + 7, top + 2), (x + 7, 46), (x, 46)], True, 3)), "tan", "brown")
        i.flat(lambda d, x=x, top=top: almond(d, x + 3.5, top + 3.4, 2.3, 1.4), "black")
    i.shape(lambda d: blob(d, [(0, 27), (12, 25), (30, 25), (47, 27), (47, 32), (30, 31), (12, 31), (0, 32)]), "red", "dred")
    i.shape(lambda d: blob(d, [(21, 28), (27, 28), (29, 36), (25, 41), (21, 36)]), "gold", "brown")
    for x, y, col in ((8, 10, "yellow"), (30, 6, "lime")):
        i.shape(lambda d, x=x, y=y: (d.ellipse([x - 4, y - 3, x + 3, y + 3]), d.rectangle([x + 2, y - 11, x + 4, y]), lobe(d, x + 4, y - 11, 120, 7, 3.5, .8)), col, "orange" if col == "yellow" else "green")
# ===== DEMÔNIO =====

if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "..", "..", "..", "saidas_scripts", "satyr", "icones"))
