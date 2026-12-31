#!/usr/bin/env python3
"""Ruptura das Nove Caudas (Z da Kitsune): texturas do fogo espiritual e dos efeitos + icone (Pillow + numpy). Segue a referencia (painel 3 / paleta):
#FFFFFF #E0F7FA #00FFFF #00E5FF #0080FF #00838F #006064, alpha 0,2-0,9. Grava em src/main/resources/assets/etherealms_races/textures/{effect,skill}.
  effect/spirit_fire.png  128x64: celulas 16x32. Linha 0 = chama solida (8 quadros: base branca quente, corpo ciano, borda verde-agua, pixels soltos no topo)
                          Linha 1 = chama "dissolvendo" em xadrez (8 quadros), usada como halo externo da malha.
  effect/spirit_band.png  32x8   faixa de energia (aneis em volta das caudas)      effect/spirit_ring.png 64x64  aneis concentricos (onda de choque / aura)
  effect/spirit_cube.png  16x16  cubo translucido (fragmentos de explosao)          effect/spirit_ray.png  8x32   raio de energia
Pode rodar de novo (sobrescreve)."""
import math, pathlib
import numpy as np
from PIL import Image
ROOT = pathlib.Path(__file__).resolve().parents[3] / 'src/main/resources/assets/etherealms_races/textures'
H = lambda s: tuple(int(s[i:i + 2], 16) for i in (1, 3, 5))
WHITE, ICE, CYAN, CYAN2, BLUE, TEAL, DEEP = map(H, ('#FFFFFF', '#E0F7FA', '#00FFFF', '#00E5FF', '#0080FF', '#00838F', '#006064'))
def hn(x, y, f, s=0): v = math.sin(x * 12.9898 + y * 78.233 + f * 37.719 + s * 3.1) * 43758.5453; return v - math.floor(v)
def put(im, x, y, c, a=255):
    if 0 <= x < im.shape[1] and 0 <= y < im.shape[0]: im[y, x] = (*c, a)

def flame(f, dither=False):
    """Gota de fogo: base arredondada, mais larga a ~25% da altura, ponta que afina e entorta; lingua lateral; branco so na base."""
    im = np.zeros((32, 16, 4), np.uint8); ph = f / 8 * math.tau; fl = 0.5 + 0.5 * math.sin(f * 1.9)
    for y in range(32):
        t = (31 - y) / 31.0
        prof = math.sin(math.pi * min(1.0, (t + 0.07) ** 0.58 * 0.99))
        hw = 6.9 * max(prof, 0) * (0.93 + 0.07 * fl) * (1 - 0.12 * hn(0, y, f))
        cx = 7.6 + math.sin(ph) * 2.6 * t ** 1.7 + math.sin(f * 0.8 + t * 6) * 0.9 * t
        for x in range(16):
            d = abs(x - cx) / max(hw, 0.3)
            tongue = 0.0
            if 0.28 < t < 0.62: tongue = max(0, 1 - abs(x - (cx + (4.2 if f % 2 else -4.2) * math.cos(ph))) / 1.6) * (1 - abs(t - 0.45) / 0.17) * 0.9   # lingua lateral que pisca
            if (d > 1.0 and tongue < 0.5) or t > 0.95: continue
            if dither and d > 0.42 and (x + y + f) % 2 and hn(x, y, f, 1) > 0.2 + 0.6 * (1 - t): continue      # xadrez que se desfaz nas bordas e para cima
            if d < 0.55 * (1 - t / 0.36) and t < 0.34: c, a = WHITE, 255
            elif d < 0.5 and t < 0.5: c, a = ICE if hn(x, y, f) < 0.5 else CYAN, 250
            elif d < 0.74: c, a = CYAN if hn(x, y, f, 2) < 0.5 else CYAN2, 240
            elif d < 0.92: c, a = CYAN2 if hn(x, y, f, 3) < 0.55 else TEAL, 220
            else: c, a = TEAL, 175
            if t > 0.5 and hn(x, y, f, 4) < 0.2 * (t - 0.35): continue                                         # bordas esfarelando no alto
            put(im, x, y, c, a)
    for k in range(5):                                                                                           # pixels soltos acima da ponta
        px, py = int(7 + math.sin(ph) * 3 + (hn(k, f, 5) - 0.5) * 8), int(0 + hn(k, f, 6) * 8)
        if im[py, px, 3] == 0: put(im, px, py, TEAL if k % 2 else CYAN2, 200 if k % 2 else 235)
    return im
sheet = np.zeros((64, 128, 4), np.uint8)
for f in range(8): sheet[0:32, f * 16:(f + 1) * 16] = flame(f); sheet[32:64, f * 16:(f + 1) * 16] = flame(f + 3, True)
Image.fromarray(sheet).save(ROOT / 'effect/spirit_fire.png')

band = np.zeros((8, 32, 4), np.uint8)                                                                    # faixa horizontal (repete em volta da cauda)
for x in range(32):
    for y in range(8):
        d = abs(y - 3.5) / 3.5; keep = hn(x, y, 1) > 0.18 + d * 0.5
        if d < 0.3: put(band, x, y, WHITE if x % 8 < 5 else ICE, 255)
        elif keep and d < 0.75: put(band, x, y, CYAN if (x + y) % 3 else CYAN2, 235)
        elif keep: put(band, x, y, TEAL, 190)
Image.fromarray(band).save(ROOT / 'effect/spirit_band.png')

ring = np.zeros((64, 64, 4), np.uint8)                                                                   # aneis concentricos (pixelados), sem preenchimento
for y in range(64):
    for x in range(64):
        r = math.hypot(x + .5 - 32, y + .5 - 32); a = math.atan2(y + .5 - 32, x + .5 - 32)
        if 29.2 < r <= 31.4: put(ring, x, y, CYAN2, 235)
        elif 31.4 < r < 32 or 27.6 < r <= 29.2: put(ring, x, y, TEAL, 150)
        elif 23.2 < r <= 25.4 and hn(x, y, 2) > 0.1: put(ring, x, y, CYAN, 215)
        elif 19.5 < r <= 21.0 and (x + y) % 2 == 0: put(ring, x, y, CYAN2, 160)
        elif 14.0 < r <= 15.6: put(ring, x, y, DEEP, 190)
        elif 9.5 < r <= 10.8 and hn(x, y, 3) > 0.35: put(ring, x, y, TEAL, 130)
        elif r < 8 and hn(x, y, 4) < 0.35 * (1 - r / 8): put(ring, x, y, ICE, 200)
Image.fromarray(ring).save(ROOT / 'effect/spirit_ring.png')

cube = np.zeros((16, 16, 4), np.uint8)
for y in range(16):
    for x in range(16):
        e = min(x, y, 15 - x, 15 - y)
        if e == 0: put(cube, x, y, ICE if (x + y) < 15 else CYAN2, 235)
        elif e == 1: put(cube, x, y, CYAN2, 150)
        else: put(cube, x, y, CYAN if hn(x, y, 5) > 0.7 else CYAN2, 95 + int(25 * hn(x, y, 6)))
put(cube, 3, 3, WHITE, 255); put(cube, 4, 3, ICE, 230); put(cube, 3, 4, ICE, 230)
Image.fromarray(cube).save(ROOT / 'effect/spirit_cube.png')

ray = np.zeros((32, 8, 4), np.uint8)
for y in range(32):
    for x in range(8):
        d = abs(x - 3.5) / 3.5; fade = (y / 31.0) ** 0.7                                                 # y=0 ponta fina, y=31 junto da explosao
        if d < 0.35: put(ray, x, y, WHITE if fade > 0.5 else ICE, int(255 * fade))
        elif d < 0.75: put(ray, x, y, CYAN, int(220 * fade))
        elif d < 1: put(ray, x, y, CYAN2, int(120 * fade))
Image.fromarray(ray).save(ROOT / 'effect/spirit_ray.png')

# icone da habilidade (128x128)
S = 128; ic = np.zeros((S, S, 4), np.uint8)
for y in range(S):
    for x in range(S):
        r = math.hypot(x - 64, y - 112) / 105; t = max(0, 1 - r); ic[y, x] = (int(6 + 14 * t ** 0.7), int(24 + 40 * t ** 0.7), int(50 + 60 * t ** 0.7), 255)
        if x < 3 or y < 3 or x > S - 4 or y > S - 4: ic[y, x] = (*CYAN2, 255)
for a in np.linspace(-1.2, 1.2, 9):                                                                       # nove caudas claras em leque
    for s in range(0, 44):
        x, y = int(64 + math.sin(a) * s * 1.05), int(114 - math.cos(a) * s * 1.05)
        for d in (0, 1): put(ic, x + d, y, (236, 236, 244), 255)
for i, a in enumerate(np.linspace(-1.2, 1.2, 9)):                                                         # chama flutuando acima de cada ponta
    fl = Image.fromarray(flame(i)).resize((32, 64), Image.NEAREST); cx, cy = 64 + math.sin(a) * 58, 114 - math.cos(a) * 58 - 40
    base = Image.fromarray(ic); base.alpha_composite(fl, (int(cx - 16), int(max(0, cy - 32)))); ic = np.array(base)
Image.fromarray(ic).save(ROOT / 'skill/ninefold_rupture.png')
print('ok')
