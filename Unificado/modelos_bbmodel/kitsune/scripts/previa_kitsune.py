#!/usr/bin/env python3
"""Previa (PNG estatico + GIF animado) lida DIRETO do kitsune_ears_tails.bbmodel: grupos, cubos, rotacoes e keyframes da idle_kitsune. Uso: previa_kitsune.py <bbmodel> <png> <gif>"""
import json, math, sys
import numpy as np
from PIL import Image, ImageDraw
d = json.load(open(sys.argv[1])); E = {e['uuid']: e for e in d['elements']}; G = {g['uuid']: g for g in d['groups']}
anim = d['animations'][0]; AN = {u: v for u, v in anim['animators'].items()}; LEN = anim['length']
def Rm(rx, ry, rz):
    a, b, c = map(math.radians, (rx, ry, rz))
    return np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]]) @ np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]) @ np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
def val(u, t):
    a = AN.get(u)
    if not a: return np.zeros(3)
    ks = sorted([k for k in a.get('keyframes', []) if k['channel'] == 'rotation'], key=lambda k: k['time'])
    if not ks: return np.zeros(3)
    f = lambda k: np.array([float(k['data_points'][0][c]) for c in 'xyz'])
    t = t % LEN
    for i in range(len(ks) - 1):
        if ks[i]['time'] <= t <= ks[i + 1]['time']:
            w = (t - ks[i]['time']) / max(1e-6, ks[i + 1]['time'] - ks[i]['time']); return f(ks[i]) * (1 - w) + f(ks[i + 1]) * w
    return f(ks[-1])
def polys(t):
    out = []
    def walk(n, chain):
        g = G[n['uuid']]; ch = chain + [(np.array(g['origin'], float), Rm(*(np.array(g['rotation'], float) + val(n['uuid'], t))))]
        for c in n['children']:
            if isinstance(c, dict): walk(c, ch)
            else:
                e = E[c]; f, to = np.array(e['from'], float), np.array(e['to'], float)
                V = np.array([[x, y, z] for x in (f[0], to[0]) for y in (f[1], to[1]) for z in (f[2], to[2])])
                if e.get('rotation') and any(e['rotation']): V = np.array([np.array(e['origin']) + Rm(*e['rotation']) @ (v - np.array(e['origin'])) for v in V])
                for o, R in reversed(ch): V = np.array([o + R @ (v - o) for v in V])
                out.append((e['name'], V))
    for n in d['outliner']: walk(n, [])
    return out
BOD = [((-4, 12, -2), (4, 24, 2), (60, 140, 150)), ((-4, 0, -2), (4, 12, 2), (50, 50, 150)), ((-8, 12, -2), (-4, 24, 2), (90, 150, 80)), ((4, 12, -2), (8, 24, 2), (90, 150, 80)), ((-4, 24, -4), (4, 32, 4), (190, 150, 120))]
FAC = [(0, 1, 3, 2), (4, 5, 7, 6), (0, 1, 5, 4), (2, 3, 7, 6), (0, 2, 6, 4), (1, 3, 7, 5)]
def draw(t, az, el, S=10, size=420, label=''):
    W = Image.new('RGB', (size, size), (122, 132, 144)); D = ImageDraw.Draw(W); a, e = math.radians(az), math.radians(el)
    def pr(p):
        x, y, z = p[0], p[1] - 17, p[2] - 4; x, z = x * math.cos(a) - z * math.sin(a), x * math.sin(a) + z * math.cos(a)
        return (size / 2 + x * S, size / 2 + 20 - (y * math.cos(e) - z * math.sin(e)) * S, y * math.sin(e) + z * math.cos(e))
    items = []
    for lo, hi, col in BOD:
        P = [pr(((lo[0], hi[0])[i & 1], (lo[1], hi[1])[(i >> 1) & 1], (lo[2], hi[2])[(i >> 2) & 1])) for i in range(8)]; items += [(sum(P[i][2] for i in f) / 4, [P[i][:2] for i in f], col, (30, 30, 40)) for f in FAC]
    for nm, V in polys(t):
        ear = 'Ear' in nm; red = '_tip_' in nm or '_cap' in nm
        col = (206, 40, 70) if red else ((250, 226, 200) if ear else (250, 242, 226)); P = [pr(v) for v in V]
        items += [(sum(P[i][2] for i in f) / 4, [P[i][:2] for i in f], col, (110, 20, 40) if red else (150, 140, 135)) for f in FAC]
    for z, q, c, o in sorted(items, key=lambda x: -x[0]): D.polygon(q, fill=c, outline=o)
    D.text((8, 6), label, fill=(255, 255, 255)); return W
views = [(180, 6, 'Costas'), (90, 6, 'Lado'), (150, 38, '3/4 de cima'), (180, 75, 'De cima')]
S = Image.new('RGB', (840, 840))
for i, (az, el, l) in enumerate(views): S.paste(draw(0, az, el, label=l), (420 * (i % 2), 420 * (i // 2)))
S.save(sys.argv[2])
frames = [draw(i * LEN / 40, 150, 22, S=11, size=440, label='idle_kitsune %.1fs' % (i * LEN / 40)) for i in range(40)]
frames[0].save(sys.argv[3], save_all=True, append_images=frames[1:], duration=100, loop=0)
