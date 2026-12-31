"""Junta real/selvagem/viking em dwarf.bbmodel. Fontes: tools/fontes/dwarf/. Requer Pillow."""
import base64, copy, io, json, uuid
from pathlib import Path
from PIL import Image
ROOT = Path(__file__).resolve().parents[3]
SRC = ROOT / 'tools/fontes/dwarf'
DROP = 2                                        # pixels que a barba desce
NAMES = ['real', 'selvagem', 'viking']          # variação 1, 2, 3
# caixa de destino na textura 128x64 (u, v). MESMA tabela do SkinFit.java
BOX = {'Head': (0, 0), 'Hat Layer': (32, 0), 'Body': (0, 16), 'Body Layer': (34, 16),
       'Right Arm': (0, 32), 'Right Arm Layer': (20, 32), 'Left Arm': (40, 32), 'Left Arm Layer': (60, 32),
       'Right Leg': (0, 48), 'Right Leg Layer': (20, 48), 'Left Leg': (40, 48), 'Left Leg Layer': (60, 48)}

def png(im):
    b = io.BytesIO(); im.save(b, 'PNG'); return 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()

def faces(e, u, v):
    w, h, d = (round(abs(e['to'][i] - e['from'][i])) for i in range(3))
    def r(x, y, fw, fh): return [x + fw, y, x, y + fh]      # laterais espelhadas: no mod, direita = X negativo
    uv = {'west': r(u, v + d, d, h), 'north': r(u + d, v + d, w, h), 'east': r(u + d + w, v + d, d, h),
          'south': r(u + 2 * d + w, v + d, w, h), 'up': [u + d, v + d, u + d + w, v], 'down': [u + d + w, v, u + d + 2 * w, v + d]}
    for n, q in uv.items(): e['faces'][n] = {'uv': q, 'texture': 0}

def mirror_x(e):
    e['from'][0], e['to'][0] = -e['to'][0], -e['from'][0]
    if 'origin' in e: e['origin'][0] = -e['origin'][0]

out = None; elements = []; groups = []; beards = []; rings = []; textures = []
for i, name in enumerate(NAMES, 1):
    m = json.loads((SRC / f'{name}_quadrado.bbmodel').read_text(encoding='utf-8'))
    els = {e['uuid']: e for e in m['elements']}
    gr = {g['uuid']: g for g in m['groups']}
    def find(nodes, nm):
        for n in nodes:
            if isinstance(n, dict):
                if gr[n['uuid']]['name'] == nm: return n
                r = find(n['children'], nm)
                if r: return r
    beard = copy.deepcopy(find(m['outliner'], 'Beard'))
    tex = Image.open(io.BytesIO(base64.b64decode(m['textures'][1]['source'].split(',')[1]))).convert('RGBA')
    # barba em cinza claro: a cor escolhida no menu é multiplicada por cima
    lum = tex.convert('L'); a = tex.getchannel('A')
    op = sorted(l for l, al in zip(lum.getdata(), a.getdata()) if al > 127)
    k = 235 / max(1, op[int(len(op) * .95)])
    lum = lum.point(lambda p: min(255, int(p * k)))
    gray = Image.merge('RGBA', (lum, lum, lum, a))
    mine, ring_ids = [], []
    def walk(n):
        keep = []
        for c in n['children']:
            if isinstance(c, dict): walk(c); keep.append(c); continue
            e = copy.deepcopy(els[c]); e['uuid'] = str(uuid.uuid4())
            e['from'][1] -= DROP; e['to'][1] -= DROP                    # desce a barba para o rosto aparecer
            if 'origin' in e: e['origin'][1] -= DROP
            for f in e['faces'].values():
                if f.get('texture') == 1: f['texture'] = i
            if e['name'].endswith('_Ring'):              # anéis: cor fixa, fora do grupo tingido
                for f in e['faces'].values():
                    x0, y0, x1, y1 = f['uv']
                    box = (int(min(x0, x1)), int(min(y0, y1)), int(max(x0, x1) + .999), int(max(y0, y1) + .999))
                    gray.paste(tex.crop(box), box)
                ring_ids.append(e['uuid'])
            else: keep.append(e['uuid'])
            mine.append(e)
        n['children'] = keep
    def regroup(n):
        g = copy.deepcopy(gr[n['uuid']]); n['uuid'] = g['uuid'] = str(uuid.uuid4()); groups.append(g)
        g['origin'][1] -= DROP
        for c in n['children']:
            if isinstance(c, dict): regroup(c)
        return g
    walk(beard)
    # parte solta (queixo para baixo, tranças e pontas do bigode): grupo beardsway_*, com física no BbModel
    hang = [c for c in beard['children'] if gr[c['uuid']]['name'] != 'Jaw']
    beard['children'] = [c for c in beard['children'] if gr[c['uuid']]['name'] == 'Jaw']
    def sway(label, kids):
        g_ = {'uuid': str(uuid.uuid4()), 'name': f'beardsway_{label}', 'origin': [0, 19, -4], 'rotation': [0, 0, 0]}
        groups.append(g_); return {'uuid': g_['uuid'], 'children': kids}
    regroup(beard)['name'] = f'hair{i}_barba_{name}'     # hairN = aparece na variação N e pega a cor
    for c in hang:
        if isinstance(c, dict): regroup(c)
    beard['children'].append(sway(name, hang))
    rg = {'uuid': str(uuid.uuid4()), 'name': f'ears{i}_aneis_{name}', 'origin': [0, 20 - DROP, -4], 'rotation': [0, 0, 0]}
    groups.append(rg); rings.append({'uuid': rg['uuid'], 'children': [sway('aneis_' + name, ring_ids)]})
    beards.append(beard); elements += mine
    textures.append(dict(m['textures'][1], name=f'barba_{name}.png', id=str(i), uuid=str(uuid.uuid4()), source=png(gray), path='', relative_path=''))
    if out is None: out, base_els, base_gr, find0 = m, els, gr, find

# corpo base (do "real") com a UV nova
head = find0(out['outliner'], 'Head')
head['children'] = [c for c in head['children'] if not isinstance(c, dict)] + beards + rings
for e in out['elements']:
    if e['name'] in BOX:
        faces(e, *BOX[e['name']])
        if e['name'].startswith(('Right', 'Left')): mirror_x(e)
        elements.append(e)
for g in base_gr.values():
    if g['name'] in ('Waist', 'Head', 'Body', 'Right Arm', 'Left Arm', 'Right Leg', 'Left Leg'):
        if g['name'].startswith(('Right', 'Left')): g['origin'][0] = -g['origin'][0]
        groups.append(g)
skin = Image.new('RGBA', (128, 64), (160, 120, 90, 255))     # provisória: o jogo põe a skin do jogador aqui
t0 = dict(out['textures'][0], name='skin_anao.png', width=128, height=64, uv_width=128, uv_height=64, source=png(skin), path='', relative_path='')
for t in textures: t['uv_width'] = t['uv_height'] = 512
out.update(elements=elements, groups=groups, textures=[t0] + textures, resolution={'width': 128, 'height': 64})
# O corpo agora é o do próprio jogador (PlayerModelMixin): o modelo fica só com barba e anéis.
# Eles são escritos na altura da cabeça do jogador (+7); o mixin desce a cabeça e a barba vai junto.
def under(n): return [c for k in n['children'] for c in (under(k) if isinstance(k, dict) else [k])]
ids = set(under(head))
elements = [e for e in elements if e['uuid'] in ids and e['name'] not in BOX]
left = {e['uuid'] for e in elements}
def clean(n):
    n['children'] = [k for k in n['children'] if isinstance(k, dict) or k in left]
    [clean(k) for k in n['children'] if isinstance(k, dict)]
clean(head)
used = set()
def walk_ids(n): used.add(n['uuid']); [walk_ids(k) for k in n['children'] if isinstance(k, dict)]
walk_ids(head)
groups = [g for g in groups if g['uuid'] in used]
for x in elements:
    x['from'][1] += 7; x['to'][1] += 7
    if 'origin' in x: x['origin'][1] += 7
for g in groups: g['origin'][1] += 7
for g in groups:
    if g['name'].startswith(('hair', 'ears')): g['origin'] = [0, 24, 0]   # barba rígida gira no pescoço
out.update(elements=elements, groups=groups, outliner=[head])
(ROOT / 'modelos_bbmodel/dwarf/dwarf.bbmodel').write_text(json.dumps(out), encoding='utf-8')
print(len(elements), 'cubos')
