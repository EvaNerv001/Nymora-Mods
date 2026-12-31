"""Gera human/gancho_fx.bbmodel (Gancho Mecânico, X do Humano) com a textura EMBUTIDA.
Ponta em -Z. O pivô (0,0,0) é o OLHAL de trás, onde a corda se prende.
1 pixel de textura = 1 pixel do modelo (estilo Minecraft, sem suavizar).
O nome tem "fx" de propósito: o carregador não confunde com a skin do humano.
Não grava .png solto na pasta (a skin do humano poderia escolher esse .png)."""
import json, uuid, base64, io, math, random
from pathlib import Path
from PIL import Image
OUT = Path(__file__).resolve().parent.parent
random.seed(11)
# paleta: cada material é um bloco 16x16 da textura 64x32
MATS = {'ferro': (196, 196, 202), 'ferro_esc': (104, 104, 114), 'aco': (236, 238, 244), 'cobre': (196, 108, 72),
        'cobre_esc': (138, 70, 46), 'couro': (122, 74, 40), 'couro_esc': (84, 48, 26), 'olhal': (150, 150, 160)}
tex = Image.new('RGBA', (64, 32))
UV = {}
for i, (n, c) in enumerate(MATS.items()):
    ox, oy = i % 4 * 16, i // 4 * 16; UV[n] = (ox, oy)
    for x in range(16):
        for y in range(16):
            k = 1.0 + random.choice((-.1, -.05, 0, 0, 0, .05))          # ruído por pixel, como o ferro do Minecraft
            if n.startswith('couro') and (x + y) % 3 == 0: k *= .78      # trama da tira de couro
            if n.startswith('cobre') and x % 4 == 0: k *= .85            # rebites/linhas
            if n == 'aco' and y == 0: k *= 1.08                          # fio da ponta
            tex.putpixel((ox + x, oy + y), tuple(max(0, min(255, int(v * k))) for v in c) + (255,))
els = []; groups = {}
uid = lambda: str(uuid.UUID(int=random.getrandbits(128), version=4))
def cube(g, mat, x, y, z, w, h, d, rz=0, rx=0, ry=0):
    """centro (x,y,z) e tamanho (w,h,d) em pixels"""
    ox, oy = UV[mat]; f = [round(x - w / 2, 3), round(y - h / 2, 3), round(z - d / 2, 3)]; t = [round(x + w / 2, 3), round(y + h / 2, 3), round(z + d / 2, 3)]
    dims = {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}
    e = {'name': f'{g}_{mat}', 'type': 'cube', 'uuid': uid(), 'from': f, 'to': t, 'box_uv': False, 'autouv': 0,
         'origin': [x, y, z], 'rotation': [rx, ry, rz],
         'faces': {k: {'uv': [ox, oy, ox + max(1, min(16, round(a))), oy + max(1, min(16, round(b)))], 'texture': 0} for k, (a, b) in dims.items()}}
    els.append(e); groups.setdefault(g, []).append(e['uuid'])
def radial(g, mat, ang, r, z, w, h, d):
    """cubo a distância r do eixo Z, girado ang graus em Z (h = tamanho na direção para fora)"""
    a = math.radians(ang); cube(g, mat, round(-math.sin(a) * r, 3), round(math.cos(a) * r, 3), z, w, h, d, rz=ang)

# olhal (argola de trás, onde a corda amarra): quadrado vazado no plano YZ
cube('olhal', 'olhal', 0, 1.5, 1.5, 1, 1, 3); cube('olhal', 'olhal', 0, -1.5, 1.5, 1, 1, 3); cube('olhal', 'olhal', 0, 0, 2.5, 1, 2, 1)
# haste de ferro 2x2
cube('haste', 'ferro', 0, 0, -4, 2, 2, 8)
# empunhadura: tiras de couro com faixas de cobre
for z in (-1.5, -2.5, -3.5): cube('haste', 'couro' if z != -2.5 else 'couro_esc', 0, 0, z, 2.6, 2.6, 1)
cube('haste', 'cobre', 0, 0, -0.5, 2.8, 2.8, 1); cube('haste', 'cobre', 0, 0, -4.5, 2.8, 2.8, 1)
cube('haste', 'cobre_esc', 0, 0, -7.5, 3, 3, 1)
# cabeça: cubo central, espigão e ponta de aço
cube('cabeca', 'ferro_esc', 0, 0, -9, 3, 3, 2)
cube('cabeca', 'ferro', 0, 0, -10.75, 2, 2, 1.5)
cube('cabeca', 'aco', 0, 0, -12, 1, 1, 1)
# 4 garras: saem da cabeça, abrem para fora e voltam para trás (como âncora), pontas de aço
for a in (0, 90, 180, 270):
    radial('garras', 'ferro_esc', a, 2.5, -9.5, 1, 2, 1)       # sai da cabeça
    radial('garras', 'ferro', a, 3.5, -8.5, 1, 1, 2)            # dobra
    radial('garras', 'ferro', a, 4.0, -6.5, 1, 1, 2)            # volta para trás
    radial('garras', 'aco', a, 3.5, -5.0, 1, 1, 1)              # ponta (vira para dentro)
gid = {g: uid() for g in ['gancho', *groups]}
def grp(n): return {'name': n, 'uuid': gid[n], 'origin': [0, 0, 0], 'rotation': [0, 0, 0], 'export': True, 'visibility': True}
def b64(im):
    b = io.BytesIO(); im.save(b, 'PNG'); return 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()
model = {'meta': {'format_version': '5.0', 'model_format': 'free', 'box_uv': False}, 'name': 'gancho_fx', 'model_identifier': 'gancho_fx',
         'resolution': {'width': 64, 'height': 32}, 'elements': els,
         'groups': [grp(n) for n in gid],
         'outliner': [{'uuid': gid['gancho'], 'isOpen': True, 'children': [{'uuid': gid[g], 'children': c} for g, c in groups.items()]}],
         'textures': [{'name': 'gancho_fx.png', 'id': '0', 'uuid': uid(), 'width': 64, 'height': 32, 'uv_width': 64, 'uv_height': 32, 'source': b64(tex)}],
         'animations': []}
(OUT / 'gancho_fx.bbmodel').write_text(json.dumps(model))

# corda (textura do mod, repete ao longo do comprimento): 4x8, trançada, 2 tons de marrom
ROPE = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/etherealms_races/textures/entity/gancho_corda.png'
rope = Image.new('RGBA', (4, 8))
for y in range(8):
    for x in range(4):
        light = ((x + y) // 2) % 2 == 0                                  # fios em diagonal (trança)
        c = (168, 120, 72) if light else (110, 74, 42)
        if (x + y) % 4 == 3: c = (82, 54, 30)                             # sombra entre os fios
        rope.putpixel((x, y), c + (255,))
ROPE.parent.mkdir(parents=True, exist_ok=True); rope.save(ROPE)
print(len(els), 'cubos ->', OUT / 'gancho_fx.bbmodel', '|', ROPE)
