#!/usr/bin/env python3
"""Chifres FOFOS do Cute Imp nas 3 evolucoes (unholy_summon_cute, _cute_2, _cute_3): curtos, gordinhos, creme com ponta rosa.
Os aneis dourados das evolucoes 2 e 3 (horn_ring_*) sao mantidos e reposicionados em volta do chifre novo.
Rode na raiz do projeto. So funciona nos arquivos com o chifre ANTIGO (15 cubos horn_*_N); sobrescreve os .bbmodel/.png."""
import json, base64, io, uuid
from PIL import Image
# (tamanho, afastamento lateral, altura extra). Na 2a evolucao o capuz dourado vai ate y=23,8: o chifre nasce acima dele; na 3a o chifre abre para os lados da coroa
STAGES = {'unholy_summon_cute': (1.0, 0, 0), 'unholy_summon_cute_2': (1.15, .6, 3.8), 'unholy_summon_cute_3': (1.2, 1.4, 0)}
BASE_TOP = 20.4                                                                                      # topo do cranio na fase 1
COLORS = [(238, 200, 176), (250, 222, 196), (255, 160, 180), (255, 236, 224)]                        # base, meio, ponta, brilho
N = 10                                                                                               # cubos por chifre: mais cubos = curva mais lisa
RING_AT = {3: 0.3, 4: 0.55}                                                                          # horn_ring_*_3 e _4 -> posicao (0..1) ao longo do chifre
def curve(t):
    """Chifre curvado para fora e para cima, afinando suavemente. Devolve (x, y, largura, altura do cubo, cor)."""
    x = 3.2 + 2.9 * t ** 1.35
    y = 20.9 + 4.5 * t
    w = 3.1 - 2.1 * t ** 0.85
    return x, y, w, 4.5 / (N - 1) * 1.45, (0 if t < .45 else 1 if t < .78 else 2)
PARTS = [curve(i / (N - 1)) for i in range(N)]

for name, (size, dx, ext) in STAGES.items():
    path = f'modelos_bbmodel/demon/{name}.bbmodel'
    d = json.load(open(path))
    im = Image.open(io.BytesIO(base64.b64decode(d['textures'][0]['source'].split(',')[1]))).convert('RGBA'); px = im.load()
    X, Y = next((x, y) for y in range(im.height - 1, 0, -1) for x in range(0, im.width - 8, 8) if all(px[x + i, y][3] == 0 for i in range(8)))
    for i, c in enumerate(COLORS): px[X + i, Y] = c + (255,)
    E = {e['uuid']: e for e in d['elements']}
    byname = {}
    def walk(ns):
        for n in ns:
            if not isinstance(n, str): byname[n['name']] = n; walk(n['children'])
    walk(d['outliner'])
    top = max(e['to'][1] for e in d['elements'] if e['name'] == 'skull_y')
    dy = top - BASE_TOP + ext                                                                            # a cabeca sobe nas evolucoes com almofada
    tmpl = next(e for e in d['elements'] if e['name'] == 'horn_right_0')
    tex = tmpl['faces']['north']['texture']
    face = lambda i: {'uv': [X + i + .25, Y + .1, X + i + .75, Y + .9], 'texture': tex}
    def spot(side, i):
        s = -1 if side == 'right' else 1
        x, y, w, h, c = PARTS[i] if isinstance(i, int) else curve(i)
        x0, y0 = PARTS[0][0], PARTS[0][1]
        return s * (x0 + (x - x0) * size + dx), y0 + (y - y0) * size + dy, w * size, h * size, c
    for side in ('right', 'left'):
        g = byname[f'horn_{side}']
        old = [c for c in g['children'] if isinstance(c, str) and E[c]['name'].startswith('horn_') and 'ring' not in E[c]['name']]
        assert len(old) == 15, (name, len(old))
        d['elements'] = [e for e in d['elements'] if e['uuid'] not in old]
        g['children'] = [c for c in g['children'] if c not in old]
        for i in range(len(PARTS)):
            cx, cy, w, h, c = spot(side, i)
            e = json.loads(json.dumps(tmpl)); e.update(name=f'horn_{side}_{i}', uuid=str(uuid.uuid4()), origin=[cx, cy, -1.8], rotation=[0, 0, 0])
            e['from'] = [round(cx - w / 2, 3), round(cy - h / 2, 3), round(-1.8 - w / 2, 3)]; e['to'] = [round(cx + w / 2, 3), round(cy + h / 2, 3), round(-1.8 + w / 2, 3)]
            e['faces'] = {k: face(c if k != 'up' else min(c + 1, 3)) for k in ('north', 'east', 'south', 'west', 'up', 'down')}
            d['elements'].append(e); g['children'].append(e['uuid'])
        for n, i in RING_AT.items():    # i = t                                                                  # aneis dourados: abracam o chifre
            r = next((e for e in d['elements'] if e['name'] == f'horn_ring_{side}_{n}'), None)
            if r is None: continue
            cx, cy, w, h, c = spot(side, i)
            r['from'] = [round(cx - w / 2 - .45, 3), round(cy - .4, 3), round(-1.8 - w / 2 - .45, 3)]; r['to'] = [round(cx + w / 2 + .45, 3), round(cy + .4, 3), round(-1.8 + w / 2 + .45, 3)]
            r['origin'] = [cx, cy, -1.8]; r['rotation'] = [0, 0, 0]
    b = io.BytesIO(); im.save(b, 'PNG'); d['textures'][0]['source'] = 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()
    im.save(f'modelos_bbmodel/demon/{name}.png')
    json.dump(d, open(path, 'w'), separators=(',', ':'))
    print('ok', name, 'dy', round(dy, 2))
