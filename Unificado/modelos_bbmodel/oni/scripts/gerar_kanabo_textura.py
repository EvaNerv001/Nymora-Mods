#!/usr/bin/env python3
"""Textura do KANABÔ (atlas 64x32, regiões 16x16 + 8x8) na paleta do manual: #181412 #382A22 #553E30 #2E3038 #4A4D56. Sem gema.
Regiões (px): WOOD 0,0 | WRAP 16,0 (couro trançado) | IRON 32,0 | HEAD 48,0 (madeira escura da cabeça) | TIP 8,16 8x8 (ponta do espinho) | DARK 0,16 8x8.
Uso: python3 gerar_kanabo_textura.py   (Pillow)"""
import os, random
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../../src/main/resources/assets/etherealms_races/textures/entity/kanabo.png")
C = dict(k=(24, 20, 18), d=(56, 42, 34), m=(85, 62, 48), l=(120, 90, 66), i0=(46, 48, 56), i1=(74, 77, 86), i2=(112, 116, 128), i3=(150, 154, 166))
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0)); px = im.load(); R = random.Random(7)
def put(x, y, c): px[x, y] = C[c] + (255,)
for y in range(16):
    for x in range(16):
        # madeira: veios verticais
        v = (x * 7 + (R.random() < .12) * 3) % 5
        put(x, y, "d" if v == 0 else "m" if v < 4 else "l" if R.random() < .15 else "m")
        # couro trançado: losangos em diagonal
        d1, d2 = (x + y) % 6, (x - y) % 6
        put(16 + x, y, "k" if d1 == 0 or d2 == 0 else "l" if (d1 == 1 and d2 == 1) else "d" if (x + y) % 2 else "m")
        # ferro: placa com borda escura, rebites e riscos
        e = x in (0, 15) or y in (0, 15)
        put(32 + x, y, "i0" if e else "i2" if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)) else "i1" if R.random() > .12 else "i0")
        # cabeça: madeira escura com nós e arranhões
        g = (x * 5 + y // 5) % 6
        put(48 + x, y, "k" if (x - 8) ** 2 + (y - 8) ** 2 < 5 and (x + y) % 2 == 0 else "d" if g == 0 else "l" if R.random() < .08 else "m")
for y in range(8):
    for x in range(8):
        put(8 + x, 16 + y, "i3" if x < 2 or y < 2 else "i1" if x < 5 else "i0")      # ponta: luz de um lado, sombra do outro
        put(x, 16 + y, "k" if (x + y) % 3 else "i0")
os.makedirs(os.path.dirname(OUT), exist_ok=True); im.save(OUT); print("ok", OUT)
