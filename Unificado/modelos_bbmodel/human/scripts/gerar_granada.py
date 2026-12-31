"""Gera human/granada_fx.bbmodel (Granada de Redstone, Z do Humano) com a textura EMBUTIDA (sem .png solto).
Centro do corpo em (0,0,0), em pixels; 1 pixel de textura = 1 pixel do modelo (estilo Minecraft).
Nome com "fx": o carregador não confunde com a skin do humano."""
import json, uuid, base64, io, random
from pathlib import Path
from PIL import Image
OUT = Path(__file__).resolve().parent.parent
random.seed(21)
MATS = {'ferro_esc': (66, 66, 76), 'ferro': (140, 140, 152), 'redstone': (240, 36, 24), 'redstone_esc': (176, 20, 14),
        'cobre': (206, 118, 74), 'aco': (214, 216, 226), 'brilho': (255, 140, 110), 'gomo': (38, 38, 46)}
tex = Image.new('RGBA', (64, 32)); UV = {}
for i, (n, c) in enumerate(MATS.items()):
    ox, oy = i % 4 * 16, i // 4 * 16; UV[n] = (ox, oy)
    for x in range(16):
        for y in range(16):
            k = 1.0 + random.choice((-.12, -.06, 0, 0, .06))
            if n == 'ferro_esc' and (x % 2 == 0) != (y % 2 == 0) and random.random() < .3: k *= .8   # gomos/riscos
            if n == 'redstone' and random.random() < .2: k = 1.25                                       # pontinhos acesos
            tex.putpixel((ox + x, oy + y), tuple(max(0, min(255, int(v * k))) for v in c) + (255,))
els = []; groups = {}
uid = lambda: str(uuid.UUID(int=random.getrandbits(128), version=4))
def cube(g, mat, x, y, z, w, h, d, rz=0):
    ox, oy = UV[mat]
    f = [x - w / 2, y - h / 2, z - d / 2]; t = [x + w / 2, y + h / 2, z + d / 2]
    dims = {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}
    e = {'name': f'{g}_{mat}', 'type': 'cube', 'uuid': uid(), 'from': f, 'to': t, 'box_uv': False, 'autouv': 0, 'origin': [x, y, z], 'rotation': [0, 0, rz],
         'faces': {k: {'uv': [ox, oy, ox + max(1, min(16, round(a))), oy + max(1, min(16, round(b)))], 'texture': 0} for k, (a, b) in dims.items()}}
    els.append(e); groups.setdefault(g, []).append(e['uuid'])
# corpo "abacaxi" arredondado (cantos cortados em camadas), 6x6x6 px
cube('corpo', 'ferro_esc', 0, 0, 0, 5, 6, 5)
cube('corpo', 'ferro_esc', 0, 0, 0, 6, 4, 5); cube('corpo', 'ferro_esc', 0, 0, 0, 5, 4, 6)
cube('corpo', 'gomo', 0, 0, 0, 6.02, 2, 3); cube('corpo', 'gomo', 0, 0, 0, 3, 2, 6.02)          # gomos mais escuros no meio de cada face
# sulcos de redstone ACESA em grade (as linhas do abacaxi)
for y in (-1.25, 1.25):
    cube('faixas', 'redstone', 0, y, 0, 6.12, .5, 5.12); cube('faixas', 'redstone', 0, y, 0, 5.12, .5, 6.12)
cube('faixas', 'redstone_esc', 0, 0, 0, .5, 4.1, 6.12); cube('faixas', 'redstone_esc', 0, 0, 0, 6.12, 4.1, .5)
# fundo e pescoço de ferro
cube('topo', 'ferro', 0, -3.4, 0, 3, .8, 3)
cube('topo', 'ferro', 0, 3.4, 0, 3, .8, 3)
cube('topo', 'aco', 0, 4.2, 0, 2, 1, 2)
cube('topo', 'brilho', 0, 4.95, 0, 1, .5, 1)                                                 # espoleta acesa
# alavanca (colher) de aço descendo pela lateral
cube('topo', 'aco', 1.6, 4.5, 0, 2.2, .6, 1); cube('topo', 'aco', 3.0, 2.2, 0, .6, 4.4, 1)
# argola do pino (cobre), vazada
for x, y, w, h in ((-1.9, 4.2, .6, 1.8), (-3.3, 4.2, .6, 1.8), (-2.6, 5.0, 2, .6), (-2.6, 3.4, 2, .6)): cube('topo', 'cobre', x, y, 0, w, h, .6)
gid = {g: uid() for g in ['granada', *groups]}
def grp(n): return {'name': n, 'uuid': gid[n], 'origin': [0, 0, 0], 'rotation': [0, 0, 0], 'export': True, 'visibility': True}
def b64(im):
    b = io.BytesIO(); im.save(b, 'PNG'); return 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()
model = {'meta': {'format_version': '5.0', 'model_format': 'free', 'box_uv': False}, 'name': 'granada_fx', 'model_identifier': 'granada_fx',
         'resolution': {'width': 64, 'height': 32}, 'elements': els, 'groups': [grp(n) for n in gid],
         'outliner': [{'uuid': gid['granada'], 'isOpen': True, 'children': [{'uuid': gid[g], 'children': c} for g, c in groups.items()]}],
         'textures': [{'name': 'granada_fx.png', 'id': '0', 'uuid': uid(), 'width': 64, 'height': 32, 'uv_width': 64, 'uv_height': 32, 'source': b64(tex)}],
         'animations': []}
(OUT / 'granada_fx.bbmodel').write_text(json.dumps(model))
print(len(els), 'cubos ->', OUT / 'granada_fx.bbmodel')
