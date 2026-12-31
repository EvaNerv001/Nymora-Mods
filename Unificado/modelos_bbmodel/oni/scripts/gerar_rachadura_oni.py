#!/usr/bin/env python3
"""Textura da RACHADURA do Esmagar o Chao (Z do Oni): textures/effect/smash_crack.png, 80x80.
O efeito desenha um quadrado de 4,8 blocos no chao (SmashFxRenderer.crack): 80 px / 4,8 blocos = ~17 px por bloco, a mesma escala do mundo do Minecraft
(a versao antiga, 256 px, tinha 3x mais pixels por bloco e parecia raiz/veia fina e serrilhada, indo ate a borda do quadrado).
Desenho: crateras de impacto com lava no centro, 10 rachaduras de bordas retas em zigue-zague que afinam ate sumir (brilham perto do centro, escurecem longe),
poucos ramos e entulho. Tudo cor chapada, sem suavizacao, e nada encosta na borda do quadrado.   Uso: python3 modelos_bbmodel/oni/scripts/gerar_rachadura_oni.py   (Pillow)"""
import math, random, os
from PIL import Image

S = 80; C = S // 2; R_MAX = 38.5
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "src", "main", "resources", "assets", "etherealms_races", "textures", "effect", "smash_crack.png")
rng = random.Random(21)
im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); px = im.load()
EDGE = (14, 9, 7); ROCK = (44, 28, 21); ROCK_L = (78, 54, 40); LAVA = (255, 112, 22); LAVA_H = (255, 190, 56); WHITE = (255, 240, 190)

def put(x, y, col, a=255):
    x, y = int(round(x)), int(round(y))
    if 0 <= x < S and 0 <= y < S and math.hypot(x - C + 0.5, y - C + 0.5) <= R_MAX: px[x, y] = col + (a,)
def disc(cx, cy, r, col):
    for yy in range(int(cy - r - 1), int(cy + r + 2)):
        for xx in range(int(cx - r - 1), int(cx + r + 2)):
            if (xx + 0.5 - cx) ** 2 + (yy + 0.5 - cy) ** 2 <= r * r: put(xx, yy, col)

def crack_path(a0, length, jitter, step=(3.0, 5.5)):
    """caminho em zigue-zague: cada trecho e reto, com mudanca brusca de direcao (rachadura de pedra, nao raiz)."""
    pts = [(C, C)]; a = a0; x, y = C, C; d = 0.0
    while d < length:
        s = rng.uniform(*step); a += rng.choice((-1, 1)) * rng.uniform(0.15, jitter) + (a0 - a) * 0.35
        x += math.cos(a) * s; y += math.sin(a) * s; d += s; pts.append((x, y))
    return pts
def width(t, w0, w1): return w0 + (w1 - w0) * t
def stroke(pts, w0, w1, col, grow=0.0, tmax=1.0):
    n = len(pts) - 1
    for i in range(n):
        (x0, y0), (x1, y1) = pts[i], pts[i + 1]; L = math.hypot(x1 - x0, y1 - y0); k = max(1, int(L * 2))
        for j in range(k + 1):
            f = j / k; t = (i + f) / n
            if t > tmax: return
            r = width(t, w0, w1) / 2 + grow
            if r > 0: disc(x0 + (x1 - x0) * f, y0 + (y1 - y0) * f, r, col)

jobs = []   # (pontos, largura inicial, final, ate onde brilha)
for i in range(10):
    a0 = i * 2 * math.pi / 10 + rng.uniform(-0.18, 0.18); L = rng.uniform(31, 37.5)
    p = crack_path(a0, L, 0.7); jobs.append((p, rng.uniform(3.4, 4.2), 0.7, 0.55))
    for _ in range(rng.choice((1, 2))):                                   # ramos curtos saindo do meio
        k = rng.randint(max(1, len(p) // 3), max(2, len(p) * 2 // 3)); bx, by = p[k]
        ba = a0 + rng.choice((-1, 1)) * rng.uniform(0.6, 1.0); bp = [(bx, by)]; x, y = bx, by; d = 0.0; bl = rng.uniform(7, 13)
        while d < bl:
            s = rng.uniform(2.5, 4.5); ba += rng.choice((-1, 1)) * rng.uniform(0.1, 0.5); x += math.cos(ba) * s; y += math.sin(ba) * s; d += s; bp.append((x, y))
        jobs.append((bp, 1.8, 0.3, 0.0))

# cratera: mancha escura irregular
for yy in range(S):
    for xx in range(S):
        dx, dy = xx + 0.5 - C, yy + 0.5 - C; ang = math.atan2(dy, dx); r = math.hypot(dx, dy)
        edge = 9.5 + 1.6 * math.sin(ang * 5 + 1.0) + 1.1 * math.sin(ang * 9 + 2.0)
        if r <= edge: put(xx, yy, ROCK if r < edge - 1.2 else ROCK_L)   # borda da cratera mais clara (terra levantada)
for p, w0, w1, glow in jobs: stroke(p, w0, w1, EDGE, grow=1.0)           # 1) contorno escuro de todas (se juntam)
for p, w0, w1, glow in jobs: stroke(p, w0, w1, ROCK)                      # 2) corpo da rachadura (rocha escura)
for p, w0, w1, glow in jobs:                                              # 3) lava por dentro, so perto do centro; mais clara e grossa ao comeco
    if glow > 0:
        stroke(p, w0 - 2.0, w1 - 0.4, LAVA, tmax=glow)
        stroke(p, w0 - 3.2, 0.0, LAVA_H, tmax=glow * 0.45)
    else: stroke(p, w0 - 1.0, 0.4, ROCK_L, tmax=0.7)                       # ramos: so o fio mais claro da quina
# cratera de lava no meio
disc(C, C, 4.6, EDGE); disc(C, C, 3.6, LAVA); disc(C, C, 2.2, LAVA_H); disc(C, C, 0.9, WHITE)
# entulho: lascas soltas ao redor, mais perto do centro que das pontas
for _ in range(70):
    a = rng.uniform(0, 2 * math.pi); r = rng.uniform(7, 30); x, y = C + math.cos(a) * r, C + math.sin(a) * r
    if px[int(x) % S, int(y) % S][3] == 0:
        col = rng.choice((ROCK, ROCK_L, EDGE)); put(x, y, col)
        if rng.random() < 0.4: put(x + 1, y, col)
im.save(OUT); print("ok:", os.path.normpath(OUT), im.size)
