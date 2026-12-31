#!/usr/bin/env python3
"""BASE COMPARTILHADA dos ícones de habilidade (pixel-art brilhante: fundo escuro com aura da cor da raça, sujeito neon com contorno e sombreado).
Paleta, classe Ico e helpers de desenho. Cada raça tem o seu icones_<raça>.py em modelos_bbmodel/<raça>/scripts/, que importa este arquivo."""
import math, os, sys, random
from PIL import Image, ImageDraw, ImageFilter, ImageChops
N = 128
SC = N / 48.0
K = (8, 4, 14)
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
def H(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255)
W = (255, 255, 255)
P = dict(red=(230, 50, 50), dred=(130, 20, 40), orange=(255, 140, 30), yellow=(255, 225, 80), gold=(255, 196, 40), cream=(255, 244, 210), green=(80, 220, 90), dgreen=(24, 110, 60), lime=(170, 240, 90),
         blue=(60, 150, 240), lblue=(150, 225, 255), dblue=(24, 70, 170), cyan=(60, 230, 240), pink=(255, 130, 210), mag=(220, 40, 160), purple=(150, 90, 235), dpurple=(70, 30, 140),
         gray=(170, 176, 192), dgray=(80, 84, 104), brown=(160, 100, 52), dbrown=(88, 52, 30), tan=(230, 190, 120), steel=(200, 215, 235), bone=(240, 232, 205), black=(30, 22, 40), white=(250, 250, 255))
OFF = [(a, b) for a in range(-2, 3) for b in range(-2, 3) if (a or b) and a * a + b * b <= 5]
OFF.sort(key=lambda p: p[0] ** 2 + p[1] ** 2)
def c(x): return P[x] if isinstance(x, str) else x

class Ico:
    def __init__(s, col):
        s.col = col; s.sub = Image.new("RGBA", (N, N), (0, 0, 0, 0)); s.rnd = random.Random(7)
    def shape(s, fn, hi, lo=None, rot=0, shade=True, ox=0, oy=0):
        hi = c(hi); lo = c(lo) if lo is not None else mix(hi, K, .45)
        m = Image.new("L", (N * 4, N * 4), 0); d = ImageDraw.Draw(m)
        class D:  # desenha em escala 4x (suaviza curvas), depois reduz e limiar -> pixel limpo
            def __getattr__(_, n):
                f = getattr(d, n)
                def g(*a, **k):
                    k.setdefault("fill", 255); a = [s._sc(v) for v in a]
                    if "width" in k: k["width"] = max(1, int(k["width"] * 4 * SC))
                    return f(*a, **k)
                return g
        fn(D())
        if rot: m = m.rotate(rot, resample=Image.BICUBIC, center=(N * 2, N * 2))
        m = m.resize((N, N), Image.BOX).point(lambda v: 255 if v > 118 else 0)
        if ox or oy: m = ImageChops.offset(m, int(ox * SC), int(oy * SC))
        import numpy as np
        M = np.array(m, dtype=np.float32) / 255.0
        hb = np.array(Image.fromarray((M * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(5.0 * SC)), dtype=np.float32) / 255.0
        hs = np.array(Image.fromarray((M * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(1.6 * SC)), dtype=np.float32) / 255.0
        h = hb * 0.75 + hs * 0.25
        gy, gx = np.gradient(h)
        bev = np.clip(0.5 + (gx * 0.7 + gy * 0.9) * -9.0, 0, 1)             # luz de cima-esquerda
        yy, xx = np.mgrid[0:N, 0:N]
        diag = np.clip((xx * .55 + yy * .9) / (N * 1.45), 0, 1)
        sh = np.clip(bev * .6 + (1 - diag) * .4, 0, 1) if shade else np.full((N, N), .5, np.float32)
        sh = np.round(sh * 7) / 7                                            # posteriza em faixas (pixel art)
        ramp = [mix(lo, K, .5), mix(lo, K, .2), lo, mix(hi, lo, .5), hi, mix(hi, W, .45), mix(hi, W, .85)] if shade else [hi] * 7
        pal = np.array(ramp, dtype=np.float32)
        idx = np.clip((sh * 6 + .5).astype(int), 0, 6)
        rgb = pal[idx]
        if shade:                                                            # reflexo (brilho especular) + borda interna escura
            spec = np.clip((hb - .55) * 3, 0, 1) * np.clip(-(gx * .6 + gy * .8) * 40, 0, 1)
            rgb = rgb + (255 - rgb) * (np.round(spec * 3) / 3 * .7)[..., None]
            er = np.array(Image.fromarray((M * 255).astype("uint8")).filter(ImageFilter.MinFilter(2 * int(SC) + 1)), dtype=np.float32) / 255
            edge = (M > .5) & (er < .5)
            rgb[edge] = rgb[edge] * .6 + np.array(K, np.float32) * .4
        lay = np.zeros((N, N, 4), np.uint8); lay[..., :3] = np.clip(rgb, 0, 255).astype(np.uint8); lay[..., 3] = (M > .5) * 255
        lay = Image.fromarray(lay, "RGBA")
        s.sub.alpha_composite(lay); return s
    def _sc(s, v):
        if isinstance(v, (list, tuple)):
            if len(v) and isinstance(v[0], (list, tuple)): return [(p[0] * 4 * SC, p[1] * 4 * SC) for p in v]
            return tuple(q * 4 * SC for q in v)
        return v
    def flat(s, fn, col, **k): return s.shape(fn, col, col, shade=False, **k)
    def dots(s, pts, col):
        o = s.sub.load(); a = int(SC)
        for x, y in pts:
            for u in range(int(x * SC), int(x * SC) + a):
                for v in range(int(y * SC), int(y * SC) + a):
                    if 0 <= u < N and 0 <= v < N: o[u, v] = (*c(col), 255)
        return s
    def render(s, seed=0):
        col = s.col; r = random.Random(seed)
        bg = Image.new("RGB", (N, N)); b = bg.load()
        dark = mix(col, K, .9); mid = mix(col, K, .62)
        for y in range(N):
            for x in range(N):
                d = math.hypot(x - N / 2 + .5, y - N / 2 + .5) / (N * .56); ang = math.atan2(y - N / 2 + .5, x - N / 2 + .5)
                ray = .5 + .5 * math.sin(ang * 7 + 1.3)
                lv = max(0, 1 - d) * (.7 + .3 * ray)
                lv = round(lv * 7) / 7
                b[x, y] = mix(dark, mid, lv)
        for _ in range(14):
            x, y = r.randint(6, N - 8), r.randint(6, N - 8)
            for u in (0, 1):
                for v in (0, 1): b[x + u, y + v] = mix(col, W, .55)
        a = s.sub.split()[3]
        g1 = a.filter(ImageFilter.GaussianBlur(2.2 * SC)).point(lambda v: min(255, int(v * 1.6)))
        g2 = a.filter(ImageFilter.GaussianBlur(7 * SC)).point(lambda v: min(255, int(v * 1.9)))
        bg = Image.composite(Image.new("RGB", (N, N), mix(col, W, .1)), bg, g2.point(lambda v: int(v * .55)))
        bg = Image.composite(Image.new("RGB", (N, N), mix(col, W, .45)), bg, g1.point(lambda v: int(v * .6)))
        # contorno escuro colorido de 1px
        px = a.load(); sp = s.sub.load(); out = bg.convert("RGBA"); o = out.load()
        for y in range(N):
            for x in range(N):
                if px[x, y] > 0: continue
                for dx, dy in OFF:
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < N and 0 <= yy < N and px[xx, yy] > 0:
                        o[x, y] = (*mix(sp[xx, yy][:3], K, .8), 255); break
        out.alpha_composite(s.sub)
        for i in range(N):
            for t in (0, 1):
                for (x, y) in ((i, t), (i, N - 1 - t), (t, i), (N - 1 - t, i)): o[x, y] = (*mix(col, K, .7 + .1 * t), 255)
        for u in range(3):
            for v in range(3 - u):
                for (x, y) in ((u, v), (N - 1 - u, v), (u, N - 1 - v), (N - 1 - u, N - 1 - v)): o[x, y] = (0, 0, 0, 0)
        return out

# ---------- helpers de forma ----------
def flame(d, cx, by, w, h, lean=0, wob=1.0):
    L, R = [], []
    for i in range(0, 21):
        t = i / 20; hw = (w / 2) * math.sin(math.pi * t ** .55) * (1 - .15 * t) * (1 + .12 * math.sin(t * 14 * wob))
        xx = cx + lean * t * t; y = by - h * t
        L.append((xx - hw, y)); R.append((xx + hw, y))
    d.polygon(L + R[::-1])
def star4(d, x, y, r, k=.28):
    pts = []
    for i in range(8):
        a = math.pi / 4 * i - math.pi / 2; rr = r if i % 2 == 0 else r * k
        pts.append((x + rr * math.cos(a), y + rr * math.sin(a)))
    d.polygon(pts)
def taper(d, p, q, w0, w1):
    dx, dy = q[0] - p[0], q[1] - p[1]; l = math.hypot(dx, dy) or 1; nx, ny = -dy / l, dx / l
    d.polygon([(p[0] + nx * w0 / 2, p[1] + ny * w0 / 2), (q[0] + nx * w1 / 2, q[1] + ny * w1 / 2), (q[0] - nx * w1 / 2, q[1] - ny * w1 / 2), (p[0] - nx * w0 / 2, p[1] - ny * w0 / 2)])
def arcpts(cx, cy, rx, ry, a0, a1, n=24):
    return [(cx + rx * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cy + ry * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]
def crescent(d, cx, cy, r, a0, a1, th):
    o = arcpts(cx, cy, r, r, a0, a1); i = arcpts(cx, cy, r - th, r - th, a1, a0); d.polygon(o + i)
def sword(i, rot, blade="steel", glow="white"):
    i.shape(lambda d: d.polygon([(24, 2), (28, 8), (28, 31), (20, 31), (20, 8)]), blade, "dgray", rot=rot)
    i.flat(lambda d: d.rectangle([23, 6, 24, 30]), glow, rot=rot)
    i.shape(lambda d: d.rectangle([14, 31, 34, 34]), "gold", "brown", rot=rot)
    i.shape(lambda d: d.rectangle([22, 34, 26, 43]), "brown", "dbrown", rot=rot)
    i.shape(lambda d: d.ellipse([21, 42, 27, 47]), "gold", "brown", rot=rot)

# ================= GEOMETRIA AVANÇADA =================
def cr(P, closed=True, n=10):
    out = []; m = len(P)
    for k in (range(m) if closed else range(m - 1)):
        p0 = P[(k - 1) % m] if (closed or k > 0) else P[0]; p1 = P[k]; p2 = P[(k + 1) % m]
        p3 = P[(k + 2) % m] if (closed or k + 2 < m) else P[-1]
        for j in range(n):
            t = j / n; t2 = t * t; t3 = t2 * t
            out.append(tuple(.5 * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t2 + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t3) for a in (0, 1)))
    if not closed: out.append(tuple(P[-1]))
    return out
def blob(d, P): d.polygon(cr(P))
def mir(P): return [(48 - x, y) for x, y in P]
def stroke(d, P, w0, w1=None, n=10):
    w1 = w0 if w1 is None else w1; q = cr(P, False, n); L = len(q)
    for k, (x, y) in enumerate(q):
        r = (w0 + (w1 - w0) * k / (L - 1)) / 2; d.ellipse([x - r, y - r, x + r, y + r])
def ribbon(d, P, w, p=.8, n=10):
    q = cr(P, False, n); L = len(q)
    for k, (x, y) in enumerate(q):
        r = max(.35, w * math.sin(math.pi * (k / (L - 1)) ** p)) / 2; d.ellipse([x - r, y - r, x + r, y + r])
def lobe(d, x, y, ang, l, w, p=.8, curve=0, n=16):
    a = math.radians(ang); ux, uy = math.sin(a), -math.cos(a); nx, ny = -uy, ux; Lp = []; Rp = []
    for k in range(n + 1):
        t = k / n; hw = w / 2 * math.sin(math.pi * t ** p); off = curve * l * t * t
        cx = x + ux * l * t + nx * off; cy = y + uy * l * t + ny * off
        Lp.append((cx + nx * hw, cy + ny * hw)); Rp.append((cx - nx * hw, cy - ny * hw))
    d.polygon(Lp + Rp[::-1])
FL = ([(24, 46), (11, 40), (7, 29), (15, 21), (14, 11), (24, 1)], [(24, 1), (27, 10), (35, 15), (41, 27), (37, 39), (24, 46)])
def flm(d, cx, by, sx, sy, lean=0):
    f = lambda p: (cx + (p[0] - 24) * sx + lean * ((46 - p[1]) / 45) ** 2, by - (46 - p[1]) * sy)
    d.polygon(cr([f(p) for p in FL[0]], False, 8) + cr([f(p) for p in FL[1]], False, 8))
def almond(d, cx, cy, w, h):
    L = [(cx - w, cy), (cx - w * .5, cy - h * .8), (cx, cy - h), (cx + w * .5, cy - h * .8), (cx + w, cy)]
    R = [(cx + w, cy), (cx + w * .5, cy + h * .8), (cx, cy + h), (cx - w * .5, cy + h * .8), (cx - w, cy)]
    d.polygon(cr(L, False, 8) + cr(R, False, 8))
def sword2(i, rot, ox=0, oy=0, blade="steel"):
    kw = dict(rot=rot, ox=ox, oy=oy)
    i.shape(lambda d: d.polygon([(24, 0), (27.5, 5), (27, 30), (21, 30), (20.5, 5)]), blade, "dgray", **kw)
    i.flat(lambda d: d.rectangle([23.2, 6, 24.8, 28]), "white", **kw)
    i.shape(lambda d: blob(d, [(10, 33), (16, 29), (24, 31), (32, 29), (38, 33), (33, 36), (24, 34), (15, 36)]), "gold", "brown", **kw)
    i.shape(lambda d: d.rectangle([22, 34, 26, 43]), "brown", "dbrown", **kw)
    i.shape(lambda d: d.ellipse([20.5, 42, 27.5, 48]), "gold", "brown", **kw)
def wing(d, sx, sy, n, l, w, spread, a0):
    for k in range(n): lobe(d, sx, sy, a0 + spread * k, l - k * 1.0, w, .7, curve=-.08)
def teeth(d, y, xs, h, w=3.2, up=False):
    for x in xs: d.polygon([(x - w / 2, y), (x + w / 2, y), (x, y + (-h if up else h))])


ICONS = {}
def icon(name, race, seed=0):
    """Registra o ícone. `seed` = semente do render (no gerador antigo era a posição do ícone na lista: mantida para o desenho sair IGUAL)."""
    def deco(f): ICONS[name] = (f, race, seed); return f
    return deco

COLS = {"elf": 0x5AC85A, "human": 0xF0C850, "kitsune": 0xFF8C28, "draconian": 0xD23228, "fairy": 0xFF96E6, "oni": 0xBE1E3C, "orc": 0x6EA03C, "feline": 0xFAAA28, "slime": 0x78E664,
            "unicorn": 0xC896FF, "celestial": 0xFFF0AA, "vampire": 0xAA1428, "merling": 0x3CBEE6, "naga": 0x28AA82, "satyr": 0xAA8246, "demon": 0xC82878, "dwarf": 0xA0AABE}

def build(out):
    """Gera os ícones registrados em ICONS (os do script que importou este módulo) como PNG 128x128 na pasta `out`."""
    os.makedirs(out, exist_ok=True)
    for name, (fn, race, seed) in ICONS.items():
        ic = Ico(H(COLS[race])); fn(ic); im = ic.render(seed)
        im.save(os.path.join(out, name + ".png")); print("ok", name + ".png")
