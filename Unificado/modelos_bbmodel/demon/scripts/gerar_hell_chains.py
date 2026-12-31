#!/usr/bin/env python3
"""Correntes do Inferno (Z do Demonio): gera hell_chains.bbmodel + hell_chains.png (precisa de Pillow).

ATENCAO: rodar de novo SOBRESCREVE os dois arquivos (ajustes feitos a mao no Blockbench se perdem).

O que existe no arquivo (1 unidade = 1 pixel do Minecraft; alvo de referencia = humanoide 0,6 x 1,95 blocos):
  templates/   pecas que o JOGO desenha: elos de captura (finos), de aprisionamento (grossos), de ruptura
               (quebrados e fragmentos), ponta-gancho, halos de brilho e marcas do chao
  capture0..3  correntes que saem do chao; ring_legs / ring_waist / ring_arms envolvem o corpo
               cada osso "<fio>_NN" e um ponto do caminho (o jogo le POSICAO e ESCALA das animacoes)
  shards       fragmentos que voam no rompimento
  sigils, pulse marcas no chao e o ritmo da energia vermelha
Animacoes: emerge, extend, wrap, idle (loop), break. As duracoes batem com HellChainsEntity.java.
"""
import base64, io, json, math, pathlib, random, uuid
from PIL import Image, ImageDraw

OUT = pathlib.Path(__file__).resolve().parent.parent
random.seed(66)
U = lambda: str(uuid.UUID(int=random.getrandbits(128)))

# ===================================================== TEXTURA (128x128) =====================================================
TS = 128
tex = Image.new('RGBA', (TS, TS))
px = tex.load()
d = ImageDraw.Draw(tex)

def metal(ox, oy, w, h, base):
    """Metal negro gasto: granulado, riscos claros, mossas e poucas rachaduras incandescentes."""
    for y in range(h):
        for x in range(w):
            v = random.choice((-6, -3, 0, 0, 0, 3, 7))
            band = 9 if y % 8 in (1, 2) else (-5 if y % 8 == 6 else 0)      # reflexo em faixas
            px[ox + x, oy + y] = tuple(max(0, min(255, c + v + band)) for c in base) + (255,)
    for _ in range(w * h // 34):                                            # riscos
        x, y = random.randrange(w - 3), random.randrange(h)
        for i in range(random.randint(2, 3)):
            px[ox + x + i, oy + y] = (92, 82, 90, 255)
    for _ in range(w * h // 60):                                            # mossas
        x, y = random.randrange(w - 1), random.randrange(h - 1)
        px[ox + x, oy + y] = (8, 5, 8, 255)
        px[ox + x + 1, oy + y + 1] = (70, 58, 66, 255)
    for _ in range(w * h // 300):                                           # rachaduras vermelhas
        x, y = random.randrange(1, w - 3), random.randrange(1, h - 3)
        for i, c in enumerate(((120, 12, 16), (232, 48, 24), (140, 16, 18))):
            px[ox + x + i, oy + y + (i == 1)] = c + (255,)

metal(0, 0, 64, 32, (30, 25, 32))      # captura (fino)
metal(64, 0, 64, 32, (24, 20, 26))     # aprisionamento (grosso)
metal(0, 48, 64, 16, (40, 24, 28))     # ruptura (aquecido)

def noise(ox, oy, w, h, colors):
    for y in range(h):
        for x in range(w):
            px[ox + x, oy + y] = random.choice(colors)

noise(0, 32, 16, 16, [(200, 20, 18, 255), (238, 44, 20, 255), (255, 92, 28, 255), (168, 8, 20, 255)])   # veio quente
noise(16, 32, 16, 16, [(255, 150, 50, 255), (255, 90, 30, 255), (255, 206, 110, 255)])                 # brasa
noise(32, 32, 16, 16, [(255, 26, 20, 22), (230, 16, 24, 14), (255, 60, 24, 30)])                       # halo
noise(48, 32, 16, 16, [(255, 112, 36, 255), (190, 26, 18, 255), (70, 14, 16, 255), (255, 190, 90, 255)])  # fratura

# marca demoniaca do chao (64x64, simetria de 4 voltas: gira no idle sem emenda visivel)
S = 64
sg = Image.new('RGBA', (S, S))
sd = ImageDraw.Draw(sg)
C = 31.5
pol = lambda r, a: (C + r * math.cos(a), C + r * math.sin(a))
for r, col in ((30, (120, 6, 18, 255)), (28, (240, 40, 30, 255)), (19, (170, 12, 26, 255)), (7, (255, 80, 40, 255))):
    sd.ellipse((C - r, C - r, C + r, C + r), outline=col)
star = [pol(19 if k % 2 == 0 else 8, k * math.pi / 4) for k in range(8)]
sd.line(star + [star[0]], fill=(255, 52, 30, 255))
for k in range(4):
    a = k * math.pi / 2 + math.pi / 4
    sd.polygon([pol(31, a), pol(23, a - .16), pol(25, a), pol(23, a + .16)], fill=(150, 8, 20, 255), outline=(255, 70, 36, 255))
    b = k * math.pi / 2
    sd.line([pol(21, b - .2), pol(26, b), pol(21, b + .2)], fill=(255, 110, 50, 255))
    sd.line([pol(21, b), pol(27, b)], fill=(200, 24, 24, 255))
for _ in range(26):                                                         # fuligem repetida nos 4 quadrantes
    r, a = random.uniform(9, 27), random.uniform(0, math.pi / 2)
    for k in range(4):
        x, y = pol(r, a + k * math.pi / 2)
        sg.putpixel((int(round(x)), int(round(y))), (110, 8, 16, 255))
tex.paste(sg, (64, 64))

# ===================================================== GEOMETRIA =====================================================
def add(a, b): return [a[i] + b[i] for i in range(3)]
def sub(a, b): return [a[i] - b[i] for i in range(3)]
def mul(a, s): return [a[i] * s for i in range(3)]
def dot(a, b): return sum(a[i] * b[i] for i in range(3))
def cross(a, b): return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]
def norm(a):
    n = math.sqrt(dot(a, a))
    return mul(a, 1 / n) if n > 1e-9 else [0.0, 1.0, 0.0]

class Mesh:
    def __init__(s, name): s.name, s.v, s.f = name, {}, {}
    def vert(s, p):
        k = f'v{len(s.v)}'
        s.v[k] = [round(c, 3) for c in p]
        return k
    def face(s, ids, rect):
        u0, v0, u1, v1 = rect
        corners = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
        s.f[f'f{len(s.f)}'] = dict(vertices=ids, uv={i: list(corners[n % 4]) for n, i in enumerate(ids)}, texture=0)

def patch(region, w=3, h=2):
    x, y, rw, rh = region
    u, v = x + random.randrange(0, rw - w), y + random.randrange(0, rh - h)
    return (u, v, u + w, v + h)

R_CAP, R_BIND, R_BREAK = (0, 0, 64, 32), (64, 0, 64, 32), (0, 48, 64, 16)
R_HOT, R_EMBER, R_HALO, R_FRAC = (0, 32, 16, 16), (16, 32, 16, 16), (32, 32, 16, 16), (48, 32, 16, 16)

# elo = anel alongado: eixo comprido em Z, deitado no plano XZ (o buraco olha para +Y)
LINK = dict(capture=dict(L=3.8, W=2.7, r=0.33, region=R_CAP, pitch=2.45),
            bind=dict(L=5.0, W=3.8, r=0.53, region=R_BIND, pitch=2.9))

def path_points(L, W, r, per_end):
    half, R = (L - W) / 2, W / 2 - r
    pts = []
    for end, a0 in ((1, 0.0), (-1, math.pi)):
        for i in range(per_end):
            a = a0 + math.pi * i / (per_end - 1)
            pts.append([R * math.cos(a), 0.0, end * half + R * math.sin(a)])
    return pts

def tube(mesh, pts, radius, sides, region, closed=True, wear=0.0, caps=None):
    rings = []
    n = len(pts)
    for i, p in enumerate(pts):
        a = pts[(i - 1) % n] if closed or i > 0 else p
        b = pts[(i + 1) % n] if closed or i < n - 1 else p
        t = norm(sub(b, a))
        side = norm(cross([0, 1, 0], t))
        up = cross(t, side)
        ids = []
        for k in range(sides):
            an = math.tau * (k + .5) / sides
            rr = radius * (1 + random.uniform(-wear, wear))
            ids.append(mesh.vert(add(p, add(mul(side, math.cos(an) * rr), mul(up, math.sin(an) * rr)))))
        rings.append(ids)
    for i in range(n if closed else n - 1):
        A, B = rings[i], rings[(i + 1) % n]
        for k in range(sides):
            k2 = (k + 1) % sides
            mesh.face([A[k], A[k2], B[k2], B[k]], patch(region))            # normal para fora
    if not closed and caps:
        mesh.face(list(reversed(rings[0])), patch(caps, 4, 4))
        mesh.face(rings[-1], patch(caps, 4, 4))

def crack(mesh, pts, r, i0, count, lift, closed=True):
    """Veio incandescente em zigue-zague sobre a face de cima/baixo do elo."""
    n = len(pts)
    prev = None
    for s in range(count + 1):
        i = (i0 + s) % n
        p = pts[i]
        t = norm(sub(pts[(i + 1) % n], pts[(i - 1) % n]))
        side = norm(cross([0, 1, 0], t))
        zig = (0.45 if s % 2 else -0.35) * r
        c = add(p, add(mul(side, zig), [0, lift * r * 1.04, 0]))
        a, b = mesh.vert(add(c, mul(side, .11))), mesh.vert(add(c, mul(side, -.11)))
        if prev:
            mesh.face([prev[0], prev[1], b, a], patch(R_HOT, 2, 2))
        prev = (a, b)

def octa(mesh, c, rx, ry, rz, region):
    P = [mesh.vert(add(c, o)) for o in ([rx, 0, 0], [-rx, 0, 0], [0, ry, 0], [0, -ry, 0], [0, 0, rz], [0, 0, -rz])]
    for x, sx in ((0, 1), (1, -1)):
        for y, sy in ((2, 1), (3, -1)):
            for z, sz in ((4, 1), (5, -1)):
                ids = [P[x], P[y], P[z]] if sx * sy * sz > 0 else [P[x], P[z], P[y]]
                mesh.face(ids, patch(region, 2, 2))

def link_meshes(kind, per_end=6, sides=6, detail=True, label=None):
    o = LINK[kind]
    pts = path_points(o['L'], o['W'], o['r'], per_end)
    body = Mesh(label or f'metal_{kind}')
    tube(body, pts, o['r'], sides, o['region'], wear=.13 if detail else .05)
    out = [body]
    hot = Mesh(f'glow_crack_{kind}')
    n = len(pts)
    crack(hot, pts, o['r'], 1, 3, 1)
    crack(hot, pts, o['r'], n // 2 + 2, 3, -1)
    if detail:
        octa(hot, [0, 0, o['L'] / 2 - 2 * o['r'] - .12], .24, .24, .3, R_EMBER)      # brasa no contato entre os elos
    out.append(hot)
    return out

def broken_link(kind, gap, label):
    o = LINK[kind]
    pts = path_points(o['L'], o['W'], o['r'], 7)
    pts = pts[gap:] + pts[:max(0, gap - 4)]
    body = Mesh(label)
    tube(body, pts, o['r'], 6, R_BREAK, closed=False, wear=.18, caps=R_FRAC)
    hot = Mesh('glow_' + label)
    for end in (pts[0], pts[-1]):
        octa(hot, end, o['r'] * .8, o['r'] * .8, o['r'] * .8, R_FRAC)
    return [body, hot]

def fragment(label, length, radius, bend):
    pts = [[bend * math.sin(math.pi * i / 3), (i % 2) * .15, -length / 2 + length * i / 3] for i in range(4)]
    body = Mesh(label)
    tube(body, pts, radius, 4, R_BREAK, closed=False, wear=.3, caps=R_FRAC)
    hot = Mesh('glow_' + label)
    octa(hot, pts[-1], radius * .7, radius * .7, radius, R_EMBER)
    return [body, hot]

def hook():
    """Ponta das correntes de captura: lamina em losango com duas farpas curvas."""
    body, hot = Mesh('metal_hook'), Mesh('glow_hook')
    tip, base = [0, 0, 3.4], [0, 0, -.6]
    belt = [[1.15, 0, .7], [0, .45, .7], [-1.15, 0, .7], [0, -.45, .7]]
    T, B = body.vert(tip), body.vert(base)
    V = [body.vert(p) for p in belt]
    for k in range(4):
        body.face([V[k], V[(k + 1) % 4], T], patch(R_CAP, 3, 3))
        body.face([V[(k + 1) % 4], V[k], B], patch(R_CAP, 3, 3))
    for s in (1, -1):
        tube(body, [[s * .7, 0, .7], [s * 1.55, 0, .25], [s * 1.8, 0, -.7]], .24, 4, R_CAP, closed=False, caps=R_FRAC)
    octa(hot, [0, 0, 1.1], .22, .55, 1.0, R_HOT)
    return [body, hot]

def halo(kind):
    o = LINK[kind]
    m = Mesh(f'glow_halo_{kind}')
    tube(m, path_points(o['L'], o['W'], o['r'], 5), o['r'] * 1.75, 4, R_HALO)
    return [m]

def plane(label, half):
    m = Mesh(label)
    ids = [m.vert(p) for p in ([-half, 0, -half], [-half, 0, half], [half, 0, half], [half, 0, -half])]
    m.face(ids, (64, 64, 128, 128))
    return [m]

# ===================================================== ESTRUTURA =====================================================
elements, outliner, groups = [], [], {}

def group(name, pivot, parent=None, visible=True):
    g = dict(name=name, uuid=U(), origin=[round(c, 3) for c in pivot], rotation=[0, 0, 0], children=[], isOpen=False, export=True, visibility=visible)
    (groups[parent]['children'] if parent else outliner).append(g)
    groups[name] = g

def put(gname, meshes, matrix=None, visible=True):
    """Coloca as malhas dentro do grupo, centradas no pivo dele; matrix = colunas X,Y,Z da orientacao."""
    origin = groups[gname]['origin']
    for m in meshes:
        verts = m.v
        if matrix:
            X, Y, Z = matrix
            verts = {k: [round(X[i] * p[0] + Y[i] * p[1] + Z[i] * p[2], 3) for i in range(3)] for k, p in m.v.items()}
        e = dict(name=m.name, uuid=U(), type='mesh', origin=origin, rotation=[0, 0, 0], vertices=verts, faces=m.f, visibility=visible)
        elements.append(e)
        groups[gname]['children'].append(e['uuid'])

# ---- templates (o jogo desenha estes; escondidos no editor para nao atrapalhar a previa) ----
group('templates', [0, 0, 0], visible=False)
TEMPLATES = dict(
    link_capture=link_meshes('capture'), link_bind=link_meshes('bind'), link_bind_b=link_meshes('bind', label='metal_bind_b'),
    broken_a=broken_link('bind', 2, 'metal_broken_a'), broken_b=broken_link('capture', 3, 'metal_broken_b'),
    frag_a=fragment('metal_frag_a', 2.6, .5, .9), frag_b=fragment('metal_frag_b', 1.9, .42, .2), frag_c=fragment('metal_frag_c', 1.2, .55, -.4),
    hook=hook(), halo_capture=halo('capture'), halo_bind=halo('bind'),
    sigil_big=plane('glow_sigil_big', 14), sigil_small=plane('glow_sigil_small', 5.5))
for name, meshes in TEMPLATES.items():
    group('t_' + name, [0, 0, 0], 'templates', visible=False)
    put('t_' + name, meshes, visible=False)

# ===================================================== CAMINHOS =====================================================
def length(pts): return sum(math.dist(a, b) for a, b in zip(pts, pts[1:]))

def at(pts, s):
    """Ponto e tangente a uma distancia s do comeco do caminho."""
    for a, b in zip(pts, pts[1:]):
        l = math.dist(a, b)
        if s <= l and l > 1e-9:
            return add(a, mul(sub(b, a), max(0, s) / l)), norm(sub(b, a))
        s -= l
    return pts[-1][:], norm(sub(pts[-1], pts[-2]))

RINGS = dict(ring_legs=dict(y=6.0, a=5.9, b=3.9, tilt=.5, phase=0.0),
             ring_waist=dict(y=13.5, a=9.8, b=4.3, tilt=1.1, phase=1.9),
             ring_arms=dict(y=20.5, a=9.8, b=4.3, tilt=-1.4, phase=4.0))

def ring_point(name, th, k=1.0):
    o = RINGS[name]
    c, s = math.cos(th), math.sin(th)
    # superelipse (retangulo arredondado): abraca o corpo sem cortar os cantos
    return [k * o['a'] * math.copysign(abs(c) ** .5, c), o['y'] + o['tilt'] * math.sin(th + o['phase']), k * o['b'] * math.copysign(abs(s) ** .5, s)]

CAPTURES = [('ring_arms', 45), ('ring_legs', 135), ('ring_arms', 225), ('ring_waist', 315)]

def capture_paths(k):
    ring, deg = CAPTURES[k]
    th = math.radians(deg)
    gx, gz = 21 * math.cos(th), 21 * math.sin(th)
    P0 = [gx, -2.0, gz]
    P2 = ring_point(ring, th, 1.04)
    P1 = [gx * .95, P2[1] + 9.0, gz * .95]
    final = [[(1 - t) ** 2 * P0[i] + 2 * (1 - t) * t * P1[i] + t * t * P2[i] for i in range(3)] for t in (j / 48 for j in range(49))]
    rise = [[gx * (1 - .12 * t ** 2), -2 + 15 * t, gz * (1 - .12 * t ** 2)] for t in (j / 48 for j in range(49))]
    return P0, final, rise

# ===================================================== QUADROS =====================================================
CLIPS = dict(emerge=(0.40, False), extend=(0.35, False), wrap=(0.45, False), idle=(1.60, True), break_=(0.80, False))
ease_out = lambda t: 1 - (1 - t) ** 3
smooth = lambda t: t * t * (3 - 2 * t)

def times(clip):
    ln = CLIPS[clip][0]
    step = .1 if clip == 'idle' else .05
    n = int(round(ln / step))
    return [round(i * ln / n, 4) for i in range(n + 1)]

def basis(pos, T, ref_up_blend, odd):
    radial = norm([pos[0], 0, pos[2]])
    if ref_up_blend:
        w = abs(T[1])
        ref = norm(add(mul([0, 1, 0], 1 - w), mul(radial, w)))
    else:
        ref = radial
    N = norm(sub(ref, mul(T, dot(ref, T))))
    side = cross(N, T)
    if odd:                                      # elo seguinte girado 90 graus: e isso que faz os elos se entrelacarem
        side, N = N, mul(side, -1)
    return (side, N, T)                          # colunas X, Y, Z (destro)

def euler_zyx(rel):
    """rel = matriz por linhas. Angulos (graus) para R = Rz * Ry * Rx."""
    sy = max(-1.0, min(1.0, -rel[2][0]))
    y = math.asin(sy)
    if abs(sy) < .9999:
        x = math.atan2(rel[2][1], rel[2][2])
        z = math.atan2(rel[1][0], rel[0][0])
    else:
        x = math.atan2(-rel[1][2], rel[1][1])
        z = 0.0
    return [math.degrees(x), math.degrees(y), math.degrees(z)]

def rel_euler(cur, rest):
    rel = [[sum(cur[k][i] * rest[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return euler_zyx(rel)

anim = {c: {} for c in CLIPS}                    # clip -> grupo -> canal -> [(t, [x,y,z])]

def key(clip, bone, channel, t, v):
    anim[clip].setdefault(bone, {}).setdefault(channel, []).append((t, [round(c, 3) for c in v]))

def tumble(bone, rest, outward, floor_y):
    """Rompimento: o elo e arremessado, cai e some. Posicao relativa ao repouso."""
    v = add(mul(outward, random.uniform(16, 34)), [random.uniform(-6, 6), random.uniform(8, 30), random.uniform(-6, 6)])
    spin = [random.uniform(-420, 420) for _ in range(3)]
    for t in times('break_'):
        p = [v[0] * t * (1 - .35 * t), v[1] * t - 55 * t * t, v[2] * t * (1 - .35 * t)]
        p[1] = max(p[1], floor_y - rest[1])      # nao atravessa o chao
        sc = 1.0 if t <= .45 else max(0.0, 1 - (t - .45) / .35)
        key('break_', bone, 'position', t, p)
        key('break_', bone, 'rotation', t, mul(spin, t))
        key('break_', bone, 'scale', t, [sc, sc, sc])

# ---------------- correntes de captura ----------------
STRANDS = {}
for k in range(4):
    name = f'capture{k}'
    P0, final, rise = capture_paths(k)
    total = length(final)
    pitch = LINK['capture']['pitch']
    M = int(total / pitch) + 1
    group(name, [0, 0, 0])
    He = 11.0
    bones = []
    for i in range(M):                           # i = 0 base ... M-1 ponta
        from_tip = (M - 1 - i) * pitch
        rest, T = at(final, total - from_tip)
        bone = f'{name}_{i:02d}'
        group(bone, rest, name)
        odd = (M - 1 - i) % 2 == 1
        B = basis(rest, T, True, odd)
        put(bone, link_meshes('capture', per_end=5, sides=4, detail=False), B)
        bones.append(rest)
        u = i / (M - 1)
        radial = norm([P0[0], 0, P0[2]])
        tang = cross([0, 1, 0], radial)

        def frame(clip, t, path, s, offset, visible):
            if visible:
                p, Tn = at(path, s)
                p = add(p, offset)
            else:
                p, Tn = P0[:], [0, 1, 0]
            key(clip, bone, 'position', t, sub(p, rest))
            key(clip, bone, 'rotation', t, rel_euler(basis(p, Tn, True, odd), B))
            sc = 1.0 if visible else 0.0
            key(clip, bone, 'scale', t, [sc, sc, sc])

        for t in times('emerge'):                # sobe do chao, serpenteando
            f = t / CLIPS['emerge'][0]
            s = He * ease_out(f) - from_tip
            sway = math.sin(f * math.pi) * math.sin(from_tip * .55 + k) * 1.3
            frame('emerge', t, rise, s, mul(tang, sway), s >= 0)
        for t in times('extend'):                # avanca ate o alvo
            f = t / CLIPS['extend'][0]
            e = smooth(f)
            path = [[rise[j][c] + (final[j][c] - rise[j][c]) * e for c in range(3)] for j in range(len(final))]
            reveal = He + (total - He) * e
            if f >= 1:
                reveal = total
            s = reveal - from_tip
            whip = math.sin(f * math.pi) * math.sin(from_tip * .38 - f * 7 + k * 2) * 2.1 * min(1.0, from_tip / 8)
            frame('extend', t, path, s, mul(tang, whip), s >= -1e-6)
        for t in times('wrap'):                  # tranco ao esticar
            f = t / CLIPS['wrap'][0]
            jolt = math.sin(f * math.pi * 5) * (1 - f) ** 2 * 1.6 * math.sin(math.pi * u)
            if f >= 1:
                jolt = 0.0
            frame('wrap', t, final, total - from_tip, [tang[0] * jolt * .5, jolt, tang[2] * jolt * .5], True)
        for t in times('idle'):                  # vibracao
            f = t / CLIPS['idle'][0]
            vib = (math.sin(f * math.tau * 3) * .34 * math.sin(math.pi * u) + math.sin(f * math.tau * 7) * .12 * math.sin(math.tau * u))
            frame('idle', t, final, total - from_tip, [tang[0] * vib, vib * .6, tang[2] * vib], True)
        tumble(bone, rest, norm([rest[0], 0, rest[2]]), .6)
    STRANDS[name] = bones

# ---------------- correntes de aprisionamento ----------------
for name, o in RINGS.items():
    dense = [ring_point(name, math.tau * j / 360) for j in range(361)]
    total = length(dense)
    M = 2 * round(total / (2 * LINK['bind']['pitch']))
    group(name, [0, o['y'], 0])
    # a corrente se fecha a partir do ponto onde a corrente de captura chega
    start_deg = next((deg for r, deg in CAPTURES if r == name), 90)
    sx, sz = ring_point(name, math.radians(start_deg))[0::2]
    s0, acc = 0.0, 0.0
    best = 1e9
    for a, b in zip(dense, dense[1:]):
        dd = math.hypot(a[0] - sx, a[2] - sz)
        if dd < best:
            best, s0 = dd, acc
        acc += math.dist(a, b)
    bones = []
    for i in range(M):
        s = (s0 + i * total / M) % total
        rest, T = at(dense, s)
        bone = f'{name}_{i:02d}'
        group(bone, rest, name)
        B = basis(rest, T, False, i % 2 == 1)
        put(bone, link_meshes('bind', per_end=5, sides=4, detail=False), B)
        bones.append(rest)
        radial = norm([rest[0], 0, rest[2]])
        around = min(i, M - i) / (M / 2)         # fecha pelos dois lados ao mesmo tempo
        wide = mul(radial, 9.0)
        for clip in ('emerge', 'extend'):
            for t in (0.0, CLIPS[clip][0]):
                key(clip, bone, 'position', t, wide)
                key(clip, bone, 'scale', t, [0, 0, 0])
        for t in times('wrap'):
            f = t / CLIPS['wrap'][0]
            born = around * .45
            g = max(0.0, min(1.0, (f - born) / (1 - born)))
            close = 1 - ease_out(g)
            sc = 0.0 if f < born else min(1.0, g * 3.0)
            if f >= 1:
                close, sc = 0.0, 1.0
            key('wrap', bone, 'position', t, add(mul(wide, close), [0, -2.2 * close, 0]))
            key('wrap', bone, 'scale', t, [sc, sc, sc])
        for t in times('idle'):
            f = t / CLIPS['idle'][0]
            squeeze = math.sin(f * math.tau * 2) * .22
            shake = math.sin(f * math.tau * 6) * .12 * math.sin(i * 1.7)
            key('idle', bone, 'position', t, add(mul(radial, squeeze), [0, shake, 0]))
        tumble(bone, rest, radial, .6)
    STRANDS[name] = bones

# ---------------- fragmentos (so aparecem no rompimento) ----------------
group('shards', [0, 0, 0])
for i in range(22):
    ring = list(RINGS)[i % 3]
    rest = ring_point(ring, random.uniform(0, math.tau), 1.05)
    bone = f'shards_{i:02d}'
    group(bone, rest, 'shards')
    put(bone, TEMPLATES[('frag_a', 'frag_b', 'frag_c')[i % 3]])
    for clip in ('emerge', 'extend', 'wrap', 'idle'):
        key(clip, bone, 'scale', 0.0, [0, 0, 0])
    tumble(bone, rest, norm([rest[0], 0, rest[2]]), .4)
    anim['break_'][bone]['scale'][0] = (0.0, [0, 0, 0])      # nasce no 1o quadro depois do estalo

# ---------------- marcas do chao ----------------
group('sigils', [0, 0, 0])
spots = [('sigil_center', 'sigil_big', [0, .15, 0])]
for k in range(4):
    P0 = capture_paths(k)[0]
    spots.append((f'sigil_{k}', 'sigil_small', [P0[0], .22, P0[2]]))
for idx, (bone, tmpl, pos) in enumerate(spots):
    group(bone, pos, 'sigils')
    put(bone, TEMPLATES[tmpl])
    delay = 0.0 if idx else .08
    for t in times('emerge'):
        f = max(0.0, min(1.0, (t - delay) / .24))
        sc = ease_out(f) * (1 + .18 * math.sin(f * math.pi))
        key('emerge', bone, 'scale', t, [sc, 1, sc])
        key('emerge', bone, 'rotation', t, [0, -60 * (1 - ease_out(t / CLIPS['emerge'][0])), 0])
    for clip in ('extend', 'wrap'):
        key(clip, bone, 'scale', 0.0, [1, 1, 1])
    for t in times('idle'):
        f = t / CLIPS['idle'][0]
        sc = 1 + .05 * math.sin(f * math.tau * 2)
        key('idle', bone, 'scale', t, [sc, 1, sc])
        key('idle', bone, 'rotation', t, [0, 90 * f, 0])
    for t in times('break_'):
        sc = max(0.0, 1 - smooth(min(1.0, t / .6)))
        key('break_', bone, 'scale', t, [sc, 1, sc])

# ---------------- pulso da energia vermelha (o jogo le a escala X) ----------------
group('pulse', [0, 0, 0])
for clip in ('emerge', 'extend'):
    key(clip, 'pulse', 'scale', 0.0, [.6, .6, .6])
for t in times('wrap'):
    f = t / CLIPS['wrap'][0]
    v = .6 + .4 * f + .45 * math.sin(f * math.pi)
    key('wrap', 'pulse', 'scale', t, [v, v, v])
for t in times('idle'):
    v = 1 + .3 * math.sin(t / CLIPS['idle'][0] * math.tau * 2)
    key('idle', 'pulse', 'scale', t, [v, v, v])
for t, v in ((0.0, 1.7), (0.12, 1.2), (0.4, 0.0)):
    key('break_', 'pulse', 'scale', t, [v, v, v])

# ===================================================== SALVAR =====================================================
animations = []
for clip, (ln, loop) in CLIPS.items():
    animators = {}
    for bone, chans in anim[clip].items():
        kfs = []
        for ch, ks in chans.items():
            first = ks[0][1]
            if all(v == first for _, v in ks):                       # canal parado: 1 quadro basta
                ks = ks[:1]
                if (ch != 'scale' and first == [0, 0, 0]) or (ch == 'scale' and first == [1, 1, 1]):
                    continue
            kfs += [dict(channel=ch, uuid=U(), time=t, interpolation='linear', data_points=[dict(x=v[0], y=v[1], z=v[2])]) for t, v in ks]
        if kfs:
            animators[groups[bone]['uuid']] = dict(name=bone, type='bone', keyframes=kfs)
    animations.append(dict(uuid=U(), name=clip.rstrip('_'), length=ln, loop='loop' if loop else 'hold', snapping=20, animators=animators))

tex.save(OUT / 'hell_chains.png')
buf = io.BytesIO()
tex.save(buf, 'PNG')
model = dict(meta=dict(format_version='4.5', model_format='free', box_uv=False), name='hell_chains',
             resolution=dict(width=TS, height=TS), elements=elements, outliner=outliner, animations=animations,
             textures=[dict(name='hell_chains.png', id='0', uuid=U(), uv_width=TS, uv_height=TS,
                            source='data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode())])
(OUT / 'hell_chains.bbmodel').write_text(json.dumps(model, separators=(',', ':')))
print('malhas:', len(elements), '| elos por fio:', {k: len(v) for k, v in STRANDS.items()},
      '| tamanho:', (OUT / 'hell_chains.bbmodel').stat().st_size // 1024, 'KB')
