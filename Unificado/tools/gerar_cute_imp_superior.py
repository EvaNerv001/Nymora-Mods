#!/usr/bin/env python3
"""Gera modelos_bbmodel/demon/unholy_summon_cute_2.bbmodel (Cute Imp - Demonio Superior, mago) a partir do Cute Imp da fase 1.
Rode na raiz do projeto. NAO altera o original. Se editar o resultado no Blockbench, nao rode de novo (sobrescreve)."""
import json, base64, io, uuid, random, copy, math
from PIL import Image
SRC = 'modelos_bbmodel/demon/unholy_summon_cute.bbmodel'
OUT = 'modelos_bbmodel/demon/unholy_summon_cute_2'
random.seed(7)
d = json.load(open(SRC))
img = Image.open(io.BytesIO(base64.b64decode(d['textures'][0]['source'].split(',')[1]))).convert('RGBA')
px = img.load()
E = {e['uuid']: e for e in d['elements']}
byname = {}
def walk(o):
    for c in o:
        if isinstance(c, dict):
            byname[c['name']] = c
            walk(c['children'])
walk(d['outliner'])

# ---------- olhos e marcas: o fogo laranja vira magia violeta (olho continua com o mesmo desenho) ----------
done = set()
for e in d['elements']:
    for f in e['faces'].values():
        u0, v0, u1, v1 = f['uv']
        for x in range(int(min(u0, u1)), int(math.ceil(max(u0, u1)))):
            for y in range(int(min(v0, v1)), int(math.ceil(max(v0, v1)))):
                if (x, y) in done: continue
                done.add((x, y))
                r, g, b, a = px[x, y]
                if r > 170 and g > 75 and b < 140 and not (g > 215 and b > 200):
                    k = min(1.0, g / 220)          # laranja->amarelo vira violeta->rosa claro
                    px[x, y] = (int(170 + 85 * k), int(45 + 165 * k), 255, a)

# ---------- materiais pixel art ----------
MAT = {
    'skin':  [(84, 16, 32), (68, 13, 27), (58, 11, 23)],
    'red':   [(171, 27, 38), (146, 21, 35), (122, 17, 31)],
    'horn':  [(52, 34, 46), (40, 25, 37), (28, 17, 27)],
    'bone':  [(232, 220, 212), (206, 191, 184), (180, 163, 160)],
    'gold':  [(244, 198, 94), (212, 158, 58), (160, 108, 36)],
    'cloth': [(62, 28, 92), (48, 20, 76), (36, 14, 60)],
    'cloth2':[(96, 44, 138), (78, 34, 116), (60, 25, 94)],
    'gem':   [(214, 140, 255), (168, 80, 244), (112, 40, 196)],
    'core':  [(255, 232, 255), (240, 190, 255), (206, 130, 255)],
    'page':  [(238, 226, 200), (218, 203, 174), (190, 172, 146)],
}
cur = [0, 210, 0]   # x, y, altura da prateleira (area livre do atlas)
def patch(mat, w, h):
    w, h = max(1, int(round(w * 2))), max(1, int(round(h * 2)))
    if cur[0] + w + 1 > 512: cur[0], cur[1], cur[2] = 0, cur[1] + cur[2] + 1, 0
    x0, y0 = cur[0], cur[1]
    assert y0 + h < 512, 'atlas cheio'
    cur[0] += w + 1; cur[2] = max(cur[2], h)
    light, mid, dark = MAT[mat]
    for x in range(w):
        for y in range(h):
            c = mid
            if y < max(1, h // 4) or x == 0: c = light
            if y >= h - max(1, h // 4) or x == w - 1: c = dark
            n = random.choice((-9, -4, 0, 0, 4, 7))
            if mat in ('gem', 'core') and (x + y) % 5 == 1: c = light
            if mat == 'horn' and (y // 2) % 2: n -= 8
            px[x0 + x, y0 + y] = tuple(max(0, min(255, v + n)) for v in c) + (255,)
    return [x0, y0, x0 + w, y0 + h]

def uid(): return str(uuid.UUID(int=random.getrandbits(128)))
def cube(group, name, mat, x, y, z, sx, sy, sz):
    """x,y,z = CENTRO; s = tamanho."""
    fr = [round(x - sx / 2, 3), round(y - sy / 2, 3), round(z - sz / 2, 3)]
    to = [round(x + sx / 2, 3), round(y + sy / 2, 3), round(z + sz / 2, 3)]
    dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy), 'up': (sx, sz), 'down': (sx, sz)}
    e = {'name': name, 'uuid': uid(), 'type': 'cube', 'box_uv': False, 'origin': [x, y, z], 'rotation': [0, 0, 0],
         'faces': {n: {'uv': patch(mat, *s), 'texture': 0} for n, s in dims.items()}, 'from': fr, 'to': to}
    d['elements'].append(e); E[e['uuid']] = e
    byname[group]['children'].append(e['uuid'])
    return e
def bone(parent, name, origin):
    g = {'name': name, 'uuid': uid(), 'origin': origin, 'rotation': [0, 0, 0], 'isOpen': False, 'children': []}
    byname[parent]['children'].append(g); byname[name] = g
def mirror(fn):
    for s, side in ((-1, 'right'), (1, 'left')): fn(s, side)
def path(group, name, mat, pts, sizes, steps=3):
    """corrente de cubos suave passando pelos pontos."""
    n = 0
    for i in range(len(pts) - 1):
        for k in range(steps):
            t = k / steps
            p = [pts[i][a] + (pts[i + 1][a] - pts[i][a]) * t for a in range(3)]
            s = sizes[i] + (sizes[i + 1] - sizes[i]) * t
            cube(group, f'{name}_{n}', mat, p[0], p[1], p[2], s, s, s); n += 1
def crystal(group, name, x, y, z, s, h):
    cube(group, f'glow_{name}_a', 'gem', x, y, z, s, h * .55, s)
    cube(group, f'glow_{name}_b', 'gem', x, y + h * .38, z, s * .65, h * .3, s * .65)
    cube(group, f'glow_{name}_c', 'core', x, y + h * .6, z, s * .3, h * .2, s * .3)
    cube(group, f'glow_{name}_d', 'gem', x, y - h * .38, z, s * .6, h * .25, s * .6)

# ---------- CHIFRES: mais largos, curvados em arco, aneis de ouro, ponta de cristal e chifre secundario ----------
def horns(s, side):
    g = byname[f'horn_{side}']
    g['children'] = [c for c in g['children'] if not (isinstance(c, str) and E[c]['name'].startswith('horn_'))]
    main = [(s*4.6, 20.8, -2.4), (s*7.4, 23.2, -2.6), (s*10.0, 26.0, -2.2), (s*10.6, 29.4, -1.6), (s*9.0, 32.4, -1.4), (s*6.2, 34.0, -2.0), (s*4.2, 33.4, -3.0)]
    path(f'horn_{side}', f'horn_{side}', 'horn', main, [3.9, 3.5, 3.0, 2.5, 2.0, 1.5, 1.1], 4)
    cube(f'horn_{side}', f'gold_ring_{side}_a', 'gold', s*6.0, 22.0, -2.5, 4.1, 1.0, 4.1)
    cube(f'horn_{side}', f'gold_ring_{side}_b', 'gold', s*10.3, 27.8, -1.9, 3.3, .9, 3.3)
    crystal(f'horn_{side}', f'horn_tip_{side}', s*3.6, 32.8, -3.4, 1.4, 2.6)
    path(f'horn_{side}', f'horn_spur_{side}', 'horn', [(s*10.2, 26.4, -1.2), (s*12.4, 27.2, 0.2), (s*13.2, 29.4, 1.0)], [1.9, 1.3, .8], 3)
mirror(horns)

# ---------- CABECA: diadema com gema, cristal flutuante, orelhas com argolas, runas nas bochechas ----------
for x, w, h in ((0, 3.0, 1.2), (-2.6, 2.2, .8), (2.6, 2.2, .8), (-4.5, 1.8, .7), (4.5, 1.8, .7)):
    cube('head', 'gold_diadem', 'gold', x, 20.1 - abs(x) * .06, -7.35, w, h, .7)
cube('head', 'gold_gem_frame', 'gold', 0, 21.0, -7.5, 2.2, 2.2, .6)
cube('head', 'glow_diadem_gem', 'gem', 0, 21.0, -7.95, 1.4, 1.6, .5)
cube('head', 'glow_diadem_core', 'core', -.25, 21.35, -8.25, .5, .5, .2)
bone('head', 'crest_crystal', [0, 27.5, -2])
crystal('crest_crystal', 'crest', 0, 27.5, -2, 2.4, 5.2)
def facebits(s, side):
    cube('head', f'glow_rune_cheek_{side}_a', 'gem', s*7.35, 13.9, -6.1, .45, 1.7, .45)
    cube('head', f'glow_rune_cheek_{side}_b', 'gem', s*7.75, 13.2, -5.4, .45, .45, 1.4)
    cube(f'tuft_{side}', f'gold_earring_{side}', 'gold', s*9.4, 13.4, -3.0, .6, 1.4, .6)
    cube(f'tuft_{side}', f'glow_earring_gem_{side}', 'gem', s*9.4, 12.3, -3.0, .9, .9, .9)
mirror(facebits)

# ---------- MANTO DE MAGO: gola alta, ombreiras, capa curta em duas partes (balanca) e broche ----------
bone('body', 'cape', [0, 11.2, 4.6])
bone('cape', 'cape_low', [0, 7.4, 6.4])
for i, (y, w, z) in enumerate(((10.6, 10.2, 4.9), (9.2, 11.4, 5.5), (7.9, 12.6, 6.0))):
    cube('cape', f'cape_{i}', 'cloth', 0, y, z, w, 1.5, .8)
    for s in (-1, 1): cube('cape', 'gold_cape_edge', 'gold', s * (w/2 + .25), y, z, .5, 1.5, .9)
for i, (y, w, z) in enumerate(((6.5, 16.2, 6.5), (5.1, 17.2, 7.0))):
    cube('cape_low', f'cape_low_{i}', 'cloth', 0, y, z - .1 + i * .1, w - 2.6, 1.5, .8)
for k, x in enumerate((-6.4, -4.3, -2.15, 0, 2.15, 4.3, 6.4)):                       # barra em pontas
    cube('cape_low', 'cape_point', 'cloth2', x, 4.2 - (k % 2 == 0) * .4, 7.1, 1.7, 1.6, .75)
    cube('cape_low', 'gold_cape_point', 'gold', x, 3.1 - (k % 2 == 0) * .4, 7.1, .8, .6, .8)
cube('cape', 'glow_cape_sigil_v', 'gem', 0, 9.0, 6.15, .6, 3.2, .3)
cube('cape', 'glow_cape_sigil_h', 'gem', 0, 9.4, 6.15, 3.0, .6, .3)
for s in (-1, 1): cube('cape', 'glow_cape_sigil_d', 'gem', s * 1.5, 8.1, 6.3, .6, .6, .3)
def collar(s, side):
    for i, (x, y, z, h) in enumerate(((4.6, 11.4, 1.6, 2.0), (4.9, 11.9, 3.2, 3.0), (3.6, 12.2, 4.6, 3.6))):
        cube('body', f'collar_{side}_{i}', 'cloth2', s*x, y, z, 1.0, h, 1.7)
        cube('body', f'gold_collar_{side}_{i}', 'gold', s*x, y + h/2 + .2, z, 1.15, .45, 1.85)
    cube('body', f'mantle_{side}', 'cloth', s*4.5, 10.3, .4, 2.2, 1.3, 4.0)
    cube('body', f'gold_mantle_{side}', 'gold', s*4.7, 9.55, .4, 2.3, .4, 4.2)
    crystal('body', f'shoulder_{side}', s*5.4, 12.0, -.2, 1.1, 2.6)
    cube('body', f'gold_cord_{side}', 'gold', s*2.0, 10.6, -3.95, 2.6, .55, .5)
mirror(collar)
cube('body', 'gold_brooch', 'gold', 0, 10.3, -4.15, 2.4, 2.2, .6)
cube('body', 'glow_brooch', 'gem', 0, 10.3, -4.6, 1.3, 1.4, .5)
cube('body', 'gold_brooch_drop', 'gold', 0, 8.8, -4.15, .7, .9, .5)
cube('body', 'gold_belt', 'gold', 0, 6.0, -3.0, 6.6, .7, 2.0)
cube('body', 'sash', 'cloth2', 0, 4.9, -3.9, 2.4, 1.8, .45)

# ---------- BRACOS e PERNAS: braceletes com gema e runas ----------
def limbs(s, side):
    cube(f'{side}_forearm', f'gold_bracer_{side}', 'gold', s*4.35, 3.7, -3.9, 4.0, 1.0, 3.8)
    cube(f'{side}_forearm', f'glow_bracer_gem_{side}', 'gem', s*4.35, 3.7, -5.95, 1.2, 1.2, .4)
    cube(f'{side}_leg', f'gold_anklet_{side}', 'gold', s*5.6, 2.6, 2.6, 4.6, .8, 4.6)
    for i, (y, z, h) in enumerate(((5.4, 2.0, .45), (4.6, 2.8, 1.2), (3.8, 3.6, .45))):
        cube(f'{side}_leg', f'glow_rune_leg_{side}_{i}', 'gem', s*8.05, y, z, .35, h, .45)
mirror(limbs)

# ---------- ASAS: 28% maiores, veias arcanas, garra dourada e gema na articulacao ----------
def wings(s, side):
    org = byname[f'{side}_wing']['origin']; K = 1.28
    def grow(g):
        g['origin'] = [org[i] + (g['origin'][i] - org[i]) * (K if i < 2 else 1) for i in range(3)]
        for c in g['children']:
            if isinstance(c, dict): grow(c); continue
            e = E[c]
            for key in ('from', 'to', 'origin'):
                e[key] = [round(org[i] + (e[key][i] - org[i]) * (K if i < 2 else 1), 3) for i in range(3)]
    grow(byname[f'{side}_wing'])
    tip = byname[f'{side}_wing_tip']
    names = [E[c]['name'] for c in tip['children'] if isinstance(c, str)]
    for c in list(tip['children']):                                   # veias brilhantes sobre os "dedos"
        if isinstance(c, str) and '_finger_' in E[c]['name']:
            e = E[c]
            if True:
                cx = (e['from'][0] + e['to'][0]) / 2; cy = (e['from'][1] + e['to'][1]) / 2
                for z in (e['from'][2] - .12, e['to'][2] + .12): cube(f'{side}_wing_tip', f'glow_vein_{side}', 'gem', cx, cy, z, .42, (e['to'][1] - e['from'][1]) * .92, .16)
    j = tip['origin']
    cube(f'{side}_wing_tip', f'gold_joint_{side}', 'gold', j[0], j[1], j[2], 2.2, 2.2, 1.7)
    cube(f'{side}_wing_tip', f'glow_joint_{side}', 'gem', j[0], j[1], j[2] + 1.0, 1.2, 1.2, .45)
    cube(f'{side}_wing_tip', f'glow_joint_front_{side}', 'gem', j[0], j[1], j[2] - 1.0, 1.2, 1.2, .45)
    path(f'{side}_wing_tip', f'wing_claw_{side}', 'bone', [(j[0], j[1] + 1.2, j[2]), (j[0] - s*.2, j[1] + 3.0, j[2]), (j[0] - s*1.4, j[1] + 4.0, j[2])], [1.2, .9, .5], 3)
mirror(wings)

# ---------- CAUDA: aneis de ouro, espinhos e uma lanca de cristal na ponta ----------
cube('imp_tail_a', 'gold_tail_band_a', 'gold', 0, 6.3, 8.6, 3.2, 3.0, .8)
cube('imp_tail_b', 'gold_tail_band_b', 'gold', 0, 5.8, 11.8, 2.8, 2.4, .8)
for g, z, y in (('imp_tail_a', 7.2, 8.0), ('imp_tail_b', 10.6, 7.1), ('imp_tail_c', 14.4, 7.8)):
    cube(g, f'{g}_spike', 'horn', 0, y, z, .8, 1.2, .9)
    cube(g, f'{g}_spike_tip', 'red', 0, y + .9, z + .2, .45, .7, .5)
bone('imp_tail_d', 'tail_gem', [0, 16.4, 14.4])
cube('imp_tail_d', 'gold_tail_cup', 'gold', 0, 14.6, 14.4, 3.0, .9, 2.2)
for s in (-1, 1): path('imp_tail_d', f'tail_prong_{s}', 'gold', [(s*1.4, 14.8, 14.4), (s*2.5, 16.2, 14.4), (s*1.9, 18.0, 14.4)], [.9, .75, .45], 3)
crystal('tail_gem', 'tail', 0, 17.2, 14.4, 2.0, 4.6)

# ---------- MAGIA ORBITANDO: 3 fragmentos iguais (a cada 120 graus) e um grimorio flutuante ----------
bone('body', 'arcane_orbit', [0, 11, 0])
for i in range(3):
    a = math.radians(90 + i * 120)
    x, z = math.cos(a) * 12.5, math.sin(a) * 12.5
    crystal('arcane_orbit', f'orbit_{i}', round(x, 2), 9.5, round(z, 2), 1.3, 3.2)
    for k in (-1, 1): cube('arcane_orbit', f'glow_orbit_spark_{i}', 'core', round(x + k * 1.4, 2), 9.5 + k, round(z, 2), .45, .45, .45)
bone('body', 'grimoire', [-10.5, 13.5, -4])
byname['grimoire']['rotation'] = [-38, 0, 0]
for s in (-1, 1):                                                       # livro aberto
    cube('grimoire', 'book_cover', 'cloth', -10.5 + s*1.75, 13.2 + .25, -4, 3.5, .55, 4.6)
    cube('grimoire', 'book_pages', 'page', -10.5 + s*1.55, 13.9, -4, 3.0, .6, 4.1)
    cube('grimoire', 'gold_book_corner', 'gold', -10.5 + s*3.4, 13.45, -6.1, .6, .7, .6)
    cube('grimoire', 'gold_book_corner', 'gold', -10.5 + s*3.4, 13.45, -1.9, .6, .7, .6)
    for k, z in enumerate((-5.2, -4.2, -3.2)): cube('grimoire', f'glow_book_line_{k}', 'gem', -10.5 + s*(1.5 + (k % 2) * .2), 14.25, z, 2.0 - (k % 2) * .5, .1, .35)
cube('grimoire', 'gold_book_spine', 'gold', -10.5, 13.35, -4, .6, .8, 4.7)
crystal('grimoire', 'book_spark', -10.5, 16.4, -4, .8, 1.8)

def shift(g, dv):                                                     # grimorio um pouco mais para fora e para a frente, sem cruzar a asa
    g['origin'] = [g['origin'][i] + dv[i] for i in range(3)]
    for c in g['children']:
        if isinstance(c, dict): shift(c, dv); continue
        for k in ('from', 'to', 'origin'): E[c][k] = [round(E[c][k][i] + dv[i], 3) for i in range(3)]
shift(byname['grimoire'], (-2.2, -1.5, -4.0))

# ---------- ANIMACOES dos ossos novos (as originais ficam como estao) ----------
def key(an, name, ch, frames):
    g = byname[name]
    a = an['animators'].setdefault(g['uuid'], {'name': name, 'type': 'bone', 'keyframes': []})
    for t, (x, y, z) in frames:
        a['keyframes'].append({'channel': ch, 'uuid': uid(), 'time': round(t, 3), 'interpolation': 'linear', 'data_points': [{'x': x, 'y': y, 'z': z}]})
def wave(an, name, ch, base, amp, cycles, phase=0, n=16):
    L = an['length']
    key(an, name, ch, [(L*i/n, tuple(round(base[j] + amp[j]*math.sin(2*math.pi*(cycles*i/n + phase)), 3) for j in range(3))) for i in range(n+1)])
loops = {'idle', 'walk', 'run', 'fly', 'sleep', 'curiosity', 'happy', 'scared', 'attack', 'hurt', 'sleep_in', 'emerge', 'death'}
for an in d['animations']:
    n = an['name']
    if n not in loops: continue
    L = an['length']
    sleeping = n.startswith('sleep')
    turn = 360 if n in ('idle', 'happy') else 0 if sleeping else 120      # 120 = emenda perfeita com 3 fragmentos
    key(an, 'arcane_orbit', 'rotation', [(L*i/8, (0, round(turn*i/8, 2), 0)) for i in range(9)])
    if sleeping:
        key(an, 'arcane_orbit', 'position', [(0, (0, -6, 0)), (L, (0, -6, 0))])
        key(an, 'grimoire', 'position', [(0, (0, -11, 0)), (L, (0, -11, 0))])
        wave(an, 'crest_crystal', 'position', (0, -2.2, 0), (0, .3, 0), 1)
    else:
        wave(an, 'arcane_orbit', 'position', (0, 0, 0), (0, .8, 0), 1)
        wave(an, 'grimoire', 'position', (0, 0, 0), (0, 1.0, 0), 1, .3)
        wave(an, 'grimoire', 'rotation', (0, 0, 0), (4, 6, 0), 1, .1)
        wave(an, 'crest_crystal', 'position', (0, 0, 0), (0, .7, 0), 1)
    wave(an, 'crest_crystal', 'rotation', (0, 0, 0), (0, 25, 0), 1)
    wave(an, 'tail_gem', 'position', (0, 0, 0), (0, .45, 0), 1, .5)
    big = {'fly': 30, 'run': 24, 'walk': 10}.get(n, 3)
    wave(an, 'cape', 'rotation', (-big if big > 3 else 0, 0, 0), (min(big, 6)*.5, 0, 0), 2 if n == 'idle' else 1)
    wave(an, 'cape_low', 'rotation', (-big*.5 if big > 3 else 0, 0, 0), (max(2.5, big*.25), 0, 0), 2 if n == 'idle' else 1, .25)

b = io.BytesIO(); img.save(b, 'PNG')
d['textures'][0]['source'] = 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()
d['textures'][0]['name'] = 'unholy_summon_cute_2.png'
if 'name' in d: d['name'] = 'unholy_summon_cute_2'
json.dump(d, open(OUT + '.bbmodel', 'w'))
img.save(OUT + '.png')
print('cubos:', len(d['elements']), 'atlas usado ate y =', cur[1] + cur[2])
