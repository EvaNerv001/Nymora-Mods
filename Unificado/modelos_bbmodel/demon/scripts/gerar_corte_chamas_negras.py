#!/usr/bin/env python3
"""Corte das CHAMAS NEGRAS do Shadow Imp (particula shadow_slash_0..3.png, 48x48, 4 quadros).
Meia-lua ')' que voa para a DIREITA do sprite (a frente), feita de chama preta com borda violeta, ponta branco-violeta na frente e
linguas de fogo que lambem para tras e para fora; cada quadro tem linguas e faiscas diferentes (a chama pisca). Uso: python3 gerar_corte_chamas_negras.py"""
import math, os, random
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../../src/main/resources/assets/etherealms_races/textures/particle")
S = 48
PAL = dict(k=(10, 6, 16), a=(26, 12, 44), b=(52, 20, 88), c=(104, 40, 170), d=(172, 84, 240), e=(226, 170, 255), w=(252, 238, 255))
def noise(x, f, seed): return random.Random(int(x * 7.3) * 131 + f * 977 + seed).random()
def frame(f):
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); px = im.load()
    cx, cy, R = 28.0, 24.0, 18.0           # arco externo (a frente é o lado direito)
    ix, ir = 19.0, 16.0                    # arco interno (côncavo)
    for y in range(S):
        for x in range(S):
            dx, dy = x + .5 - cx, y + .5 - cy; r = math.hypot(dx, dy); th = math.atan2(dy, dx)
            inside_o = r <= R; ri = math.hypot(x + .5 - ix, y + .5 - cy); inside_i = ri < ir
            col = None
            if inside_o and not inside_i:                                          # corpo da meia-lua
                edge_o = R - r; edge_i = ri - ir                                   # distância até a borda de fora / de dentro
                col = "w" if edge_o < 1.1 and dx > -2 else "e" if edge_o < 2.2 and dx > -4 else "d" if edge_o < 3.2 else "c" if edge_i < 2.0 else "b" if edge_o < 5 else "a" if edge_i < 4.5 else "k"
                if (x + y + f) % 7 == 0 and col in ("k", "a"): col = "b"          # fumaça pulsando dentro do corpo
            elif r > R:                                                           # línguas de fogo para fora (mais compridas atrás/nas pontas)
                back = max(0.0, -dx / R)                                          # 0 na frente, 1 atrás
                tongue = (3.5 + 9.0 * back) * (0.45 + 0.9 * noise(th * 9.0, f, 1)) * (0.7 + 0.6 * abs(math.sin(th * 4 + f * 1.7)))
                d = r - R
                pxr, pyr = cx + R * dx / r, cy + R * dy / r                          # ponto da borda de onde a língua sai: só sai de onde existe corpo (não do vão da lua)
                if math.hypot(pxr - ix, pyr - cy) >= ir - 0.5 and d < tongue:
                    t = d / max(tongue, 1e-3)
                    col = "c" if t < .22 else "b" if t < .5 else "a" if t < .8 else "k"
                    if t > .85 and noise(x * 3 + y, f, 2) < .5: col = None
            if col: px[x, y] = PAL[col] + (255,)
    rnd = random.Random(f * 31 + 5)                                                # faíscas/brasas que ficam para trás
    for _ in range(14):
        x = int(rnd.uniform(0, 17)); y = int(rnd.uniform(8, 40))
        if px[x, y][3] == 0: px[x, y] = PAL[rnd.choice("dcee")] + (255,)
    return im
for f in range(4): frame(f).save(os.path.join(OUT, "shadow_slash_%d.png" % f))
print("ok")
