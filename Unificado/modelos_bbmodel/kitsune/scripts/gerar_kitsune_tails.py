#!/usr/bin/env python3
"""Kitsune: ORELHAS + 9 CAUDAS + animacao num .bbmodel so  ->  kitsune_ears_tails.bbmodel (+ kitsune_caudas.png, kitsune_orelhas.png). Precisa de Pillow e numpy.
ATENCAO: rodar de novo SOBRESCREVE esses arquivos.

As orelhas vem de scripts/orelhas_kitsune.json (extraidas de kitsune_stylev_1.bbmodel, com a animacao delas). As caudas sao geradas aqui:
  tails_root [0,12,2] > tail_1..9 > tail_N_seg1 > seg2 > seg3 > tip  (cada filho com o pivo na juncao; cauda reta em +Z, leque na rotacao de tail_N).
Sem tufos soltos: cada segmento e UM cubo liso, afinando na ponta. Cada segmento tem a sua regiao de UV; as 9 caudas dividem as mesmas regioes.
Animacao idle_kitsune (4 s, loop), REGRA: onda que viaja da base para a ponta (atraso de fase por segmento e por cauda), amplitude cresce para a ponta,
caudas simetricas (tail_5 -+ k em fase), o leque so ABRE (nunca fecha alem do repouso) e a amplitude e reduzida automaticamente ate NENHUM par de caudas se atravessar
(teste de colisao OBB em todos os quadros) nem entrar no corpo."""
TL = lambda n: 'tail1' + 'abcdefghi'[n-1]   # o mod le o NUMERO colado em 'tail' como variante: todas as caudas = variante 1 (tail1a..tail1i); '_' some na norma
import base64, io, json, math, pathlib, random, uuid
import numpy as np
from PIL import Image
HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parent
random.seed(5); rng = np.random.default_rng(5)
U = lambda: str(uuid.UUID(int=random.getrandbits(128)))
SRC = json.load(open(HERE / 'orelhas_kitsune.json'))
ROOT = [0, 12, 2]
# segmento: (nome, z inicial, z final, largura=altura). Menor que antes (21 px de comprimento) e sem tufos
SEGS = [('seg1', -0.5, 4.5, 3), ('seg2', 4.5, 9.5, 4), ('seg3', 9.5, 14.5, 4), ('tip', 14.5, 18.5, 3)]
CAP = (18.5, 20.5, 2)
JOINT = {'seg1': 0.0, 'seg2': 4.5, 'seg3': 9.5, 'tip': 14.5}
CURL = [-3, -5, -5, -4]
KINDS = {'seg1': (3, 3, 5), 'seg2': (4, 4, 5), 'seg3': (4, 4, 5), 'tip': (3, 3, 4), 'cap': (2, 2, 2)}
UVSCALE = 2                                                     # a textura tem 128x256 para uv 64x128

# ---------------- UV ----------------
place, x, y, rowh = {}, 0, 0, 0
for k, (w, h, d) in KINDS.items():
    fw, fh = 2 * d + 2 * w, d + h
    if x + fw > 64: x, y, rowh = 0, y + rowh, 0
    place[k] = (x, y); x += fw; rowh = max(rowh, fh)

# ---------------- geometria ----------------
def cube(name, kind, c, size):
    w, h, d = KINDS[kind]; u, v = place[kind]; r = lambda a, b, cw, ch: [a, b, a + cw, b + ch]
    faces = {'north': r(u + d, v + d, w, h), 'south': r(u + 2 * d + w, v + d, w, h), 'east': r(u, v + d, d, h), 'west': r(u + d + w, v + d, d, h), 'up': r(u + d, v, w, d), 'down': r(u + d + w, v, w, d)}
    return {'name': name, 'box_uv': True, 'render_order': 'default', 'locked': False, 'export': True, 'scope': 0, 'allow_mirror_modeling': True,
            'from': [round(c[i] - size[i] / 2, 3) for i in range(3)], 'to': [round(c[i] + size[i] / 2, 3) for i in range(3)], 'autouv': 0, 'color': 0,
            'origin': [round(v, 3) for v in c], 'uv_offset': [u, v], 'faces': {f: {'uv': uv, 'texture': 0} for f, uv in faces.items()}, 'type': 'cube', 'uuid': U()}
def grp(name, origin, rot, kids):
    return {'name': name, 'uuid': U(), 'origin': list(origin), 'rotation': list(rot), 'kids': kids}

def make_tail(n, P):
    k = n - 5; a = abs(k); sgn = (k > 0) - (k < 0)
    B = [ROOT[0] + k * P['sb'], P['y0'] - P['drop'] * a - (P['st'] if a % 2 else 0.0), ROOT[2]]   # bases espalhadas nas costas (nao saem todas do mesmo ponto)
    chain = None
    for idx in range(3, -1, -1):
        name, z0, z1, wd = SEGS[idx]
        kids = [cube(f'{TL(n)}_{name}_fur', name, (B[0], B[1], B[2] + (z0 + z1) / 2), (wd, wd, z1 - z0))]
        if name == 'tip': kids.append(cube(f'{TL(n)}_tip_cap', 'cap', (B[0], B[1], B[2] + (CAP[0] + CAP[1]) / 2), (2, 2, 2)))
        if chain: kids.append(chain)
        chain = grp(f'{TL(n)}_{name}', (B[0], B[1], B[2] + JOINT[name]), [CURL[idx], 0, 0], kids)
    return grp(TL(n), B, [-(P['e0'] - P['ed'] * a - (P['ez'] if a % 2 else 0.0)), sgn * (P['ys'] * a + P['c2'] * a * a), 0], [chain])
def make_tails(P): return grp('tails_root', ROOT, [0, 0, 0], [make_tail(n, P) for n in range(1, 10)])

# ---------------- cinematica + colisao (OBB) ----------------
def Rm(rx, ry, rz):
    a, b, c = map(math.radians, (rx, ry, rz))
    return np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]]) @ np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]) @ np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
def fk(node, delta, chain=(), out=None):
    out = [] if out is None else out
    ch = chain + ((np.array(node['origin'], float), Rm(*(np.array(node['rotation'], float) + np.array(delta.get(node['name'], [0, 0, 0]))))),)
    for c in node['kids']:
        if 'kids' in c: fk(c, delta, ch, out)
        else:
            cen = (np.array(c['from']) + np.array(c['to'])) / 2; Rt = np.eye(3)
            for o, R in ch: Rt = Rt @ R
            p = cen
            for o, R in reversed(ch): p = o + R @ (p - o)
            out.append((c['name'], p, Rt, (np.array(c['to']) - np.array(c['from'])) / 2))
    return out
def pen(A, B, m=0.0):
    """Profundidade de penetracao entre 2 caixas orientadas (0 = separadas)."""
    (_, ca, Ra, ha), (_, cb, Rb, hb) = A, B
    ha, hb = ha + m, hb + m
    if np.linalg.norm(ca - cb) > np.linalg.norm(ha) + np.linalg.norm(hb): return 0.0
    axes = [Ra[:, i] for i in range(3)] + [Rb[:, i] for i in range(3)]
    for i in range(3):
        for j in range(3):
            c = np.cross(Ra[:, i], Rb[:, j])
            if np.linalg.norm(c) > 1e-6: axes.append(c / np.linalg.norm(c))
    best = 1e9
    for ax in axes:
        ra = sum(ha[i] * abs(ax @ Ra[:, i]) for i in range(3)); rb = sum(hb[i] * abs(ax @ Rb[:, i]) for i in range(3))
        o = ra + rb - abs(ax @ (cb - ca))
        if o <= 0: return 0.0
        best = min(best, o)
    return best
def tail_pairs(cubes, m=0.0, w2=0.0):
    """So seg2/seg3/tip/cap (a base seg1 sai todo do mesmo ponto e se sobrepoe inevitavelmente)."""
    by = {}
    for c in cubes:
        p = c[0].split('_')
        if p[2] != 'seg1': by.setdefault(int(p[1]), []).append(c)
    wt = lambda x, y: w2 if ('_seg2_' in x[0] or '_seg2_' in y[0]) else 1.0     # a base (seg1/seg2) sempre se sobrepoe um pouco: o que nao pode cruzar sao as partes livres
    return {(i, j): sum(wt(x, y) * pen(x, y, m) for x in by[i] for y in by[j] if wt(x, y)) for i in range(1, 10) for j in range(i + 1, min(i + 4, 10))}
BODY = [((-4, 12, -2), (4, 24, 2)), ((-4, 0, -2), (4, 12, 2)), ((-8, 12, -2), (-4, 24, 2)), ((4, 12, -2), (8, 24, 2))]
BODYOBB = [('b', (np.array(lo) + np.array(hi)) / 2, np.eye(3), (np.array(hi) - np.array(lo)) / 2) for lo, hi in BODY]
def body_pen(cubes, m=0.0): return sum(pen(c, b, m) for c in cubes if '_seg1_' not in c[0] for b in BODYOBB)

# ---------------- pose em leque: busca que remove as colisoes entre caudas ----------------
def objective(P):
    cubes = fk(make_tails(P), {})
    return sum(tail_pairs(cubes, 0.6, 0.12).values()) + 3 * body_pen(cubes, 0.3) + 0.5 * max(0, P['ys'] * 4 + P['c2'] * 16 - 58) + 2.0 * sum(max(0, 12.8 - (P['y0'] - P['drop'] * a - (P['st'] if a % 2 else 0))) for a in range(5)) + 0.0
RANGE = dict(y0=(15.5, 18.0), drop=(0.0, 1.0), st=(2.0, 5.0), sb=(.8, 1.0), e0=(40, 62), ed=(2, 6), ez=(14, 32), ys=(9, 14), c2=(0, 1.0))
def sample(): return {k: float(rng.uniform(*v)) for k, v in RANGE.items()}
best = None
for _ in range(1500):
    Q = sample(); g = objective(Q)
    if best is None or g < best[1]: best = (Q, g)
P, f = best
for it in range(600):
    step = 1 - it / 600
    Q = {k: float(np.clip(P[k] + rng.normal(0, (RANGE[k][1] - RANGE[k][0]) * .08 * step + 1e-3), *RANGE[k])) for k in P}; g = objective(Q)
    if g < f: P, f = Q, g
P = {k: round(v, 2) for k, v in P.items()}; REST = dict(P)
TREE = make_tails(P)

# ---------------- animacao: onda viajante com regra ----------------
PERIOD = 4.0; W = 2 * math.pi / PERIOD
WEIGHT = [0.25, 0.6, 1.0, 1.35]; PH_SEG, PH_TAIL = 0.75, 0.22
def deltas(t, amp):
    d = {}; wt = W * t
    d['tails_root'] = [0.8 * amp * math.sin(2 * wt), 0, 0]                                   # respiracao do conjunto (todas juntas)
    for n in range(1, 10):
        k = n - 5; a = abs(k); sgn = (k > 0) - (k < 0)
        open_ = 0.5 * (1 + math.sin(wt - 0.4 * a))                                           # 0..1: o leque so abre
        d[f'tail_{n}'] = [0, sgn * (P['ys'] * a + P['c2'] * a * a) * 0.10 * amp * open_, 0]
        for j, (nm, *_ ) in enumerate(SEGS):
            ph = wt - PH_SEG * (j + 1) - PH_TAIL * a                                         # onda: base -> ponta, simetrica dos dois lados
            d[f'tail_{n}_{nm}'] = [amp * 7.0 * WEIGHT[j] * math.sin(ph), amp * 6.0 * WEIGHT[j] * math.sin(ph + math.pi / 2), 0]
    return d
FR = [i * 0.1 for i in range(40)]
base_pen = tail_pairs(fk(TREE, {}))
def violation(amp):
    worst = 0.0
    for t in FR:
        cubes = fk(TREE, deltas(t, amp)); r = tail_pairs(cubes)
        worst = max(worst, max(r[k] - base_pen[k] for k in r), body_pen(cubes) - body_pen(fk(TREE, {})))
    return worst
lo, hi = 0.0, 1.0
if violation(1.0) <= 0.02: lo = 1.0
else:
    for _ in range(9):
        mid = (lo + hi) / 2
        if violation(mid) <= 0.02: lo = mid
        else: hi = mid
AMP = round(lo, 3)

# ---------------- montagem do .bbmodel ----------------
groups, uuid_by_name = [], {}
def emit(node):
    g = {'name': node['name'], 'uuid': node['uuid'], 'export': True, 'locked': False, 'scope': 0, 'selected': False, 'visibility': True, 'origin': [round(v, 3) for v in node['origin']],
         'rotation': [round(v, 3) for v in node['rotation']], 'color': 0, 'children': [], 'reset': False, 'shade': True, 'mirror_uv': False, 'autouv': 0, 'isOpen': node['name'] == 'tails_root', 'primary_selected': False}
    groups.append(g); uuid_by_name[node['name']] = node['uuid']
    ol = {'uuid': node['uuid'], 'isOpen': g['isOpen'], 'children': []}; elements = []
    for c in node['kids']:
        if 'kids' in c: sub, els = emit(c); ol['children'].append(sub); elements += els
        else: elements.append(c); ol['children'].append(c['uuid'])
    return ol, elements
tails_ol, tail_elements = emit(TREE)
ears = SRC['node']
elements = [json.loads(json.dumps(e)) for e in SRC['elements']] + tail_elements
groups = [json.loads(json.dumps(g)) for g in SRC['groups']] + groups
outliner = [ears, tails_ol]
# textura das caudas: creme com pontas carmim (128x256; cada unidade de UV = 2x2 pixels)
tex = Image.new('RGBA', (128, 256), (0, 0, 0, 0)); px = tex.load()
CREAM = [(253, 243, 224), (246, 232, 206), (236, 219, 190), (226, 205, 172)]; CRIM = [(214, 36, 66), (190, 26, 54), (160, 18, 44), (232, 70, 94)]
for kind, (w, h, d) in KINDS.items():
    u0, v0 = place[kind]; pal = CRIM if kind in ('tip', 'cap') else CREAM
    for j in range(d + h):
        for i in range(2 * d + 2 * w):
            c = random.choices(pal, weights=[5, 4, 2, 1])[0]
            if kind == 'seg3' and j >= d + h - 2 and random.random() < .5: c = (244, 176, 170)          # transicao rosada antes da ponta
            for a in range(UVSCALE):
                for b in range(UVSCALE): px[(u0 + i) * UVSCALE + a, (v0 + j) * UVSCALE + b] = c + (255,)
def b64(im):
    b = io.BytesIO(); im.save(b, 'PNG'); return 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()
tex.save(OUT / 'kitsune_caudas.png')
ear_png = SRC['texture']['source']; (OUT / 'kitsune_orelhas.png').write_bytes(base64.b64decode(ear_png.split(',')[1]))
t0 = dict(SRC['texture_caudas_modelo']); t0.update(source=b64(tex), uuid=U(), name='kitsune_caudas.png', saved=False)
textures = [t0, SRC['texture']]
# animacao idle_kitsune: orelhas (as da fonte, intactas) + onda das caudas
animators = {u: v for u, v in SRC['idle_ear_animators'].items()}
def kf(t, rot): return {'channel': 'rotation', 'data_points': [{'x': round(rot[0], 3), 'y': round(rot[1], 3), 'z': round(rot[2], 3)}], 'uuid': U(), 'time': round(t, 3), 'color': -1, 'interpolation': 'linear'}
for name in [g['name'] for g in groups if g['name'].startswith('tail')]:
    keys = []
    for t in FR + [PERIOD]:
        dd = deltas(t % PERIOD, AMP).get(name, [0, 0, 0]); keys.append(kf(t, dd))
    animators[uuid_by_name[name]] = {'name': name, 'type': 'bone', 'rotation_global': False, 'quaternion_interpolation': False, 'keyframes': keys}
anim = dict(SRC['anim_idle']); anim['animators'] = animators
model = dict(SRC['topo']); model.update(name='kitsune_ears_tails', model_identifier='', elements=elements, groups=groups, outliner=outliner, textures=textures, animations=[anim])
(OUT / 'kitsune_ears_tails.bbmodel').write_text(json.dumps(model, separators=(',', ':')))
rest_total = sum(base_pen.values())
print('pose em leque:', REST); print('penetracao entre caudas em repouso (seg2+, sem margem):', round(rest_total, 3), '| com margem 0,5 px:', round(f, 3), '| amplitude da animacao:', AMP, '| violacao max:', round(violation(AMP), 3))
print('cubos:', len(elements), 'grupos:', len(groups), '|', (OUT / 'kitsune_ears_tails.bbmodel').stat().st_size // 1024, 'KB')
