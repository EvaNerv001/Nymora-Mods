"""Edita SO a animacao 'activation' do unholy_portal.bbmodel: circulo -> pentagrama tracado -> runas -> chamas uma a uma.
O visual final e identico (a estrela vira ladrilhos com o mesmo UV). Roda uma vez."""
import json, math, uuid, pathlib, io, base64
from PIL import Image
P = pathlib.Path(__file__).resolve().parent.parent/'unholy_portal.bbmodel'
j = json.load(open(P)); U = lambda: str(uuid.uuid4())
els = {e['uuid']: e for e in j['elements']}
G = {g['uuid']: g for g in j.get('groups', [])}
def name(n): return n.get('name') or G[n['uuid']]['name']
def find(nodes, nm):
    for n in nodes:
        if isinstance(n, dict):
            if name(n) == nm: return n
            r = find(n['children'], nm)
            if r: return r
def group(parent, nm, pivot):
    g = dict(name=nm, uuid=U(), origin=pivot, rotation=[0,0,0], children=[], isOpen=False)
    parent['children'].append(g)
    if 'groups' in j: j['groups'].append({k: v for k, v in g.items() if k != 'children'})
    return g
act = next(a for a in j['animations'] if a['name'] == 'activation')
assert find(j['outliner'], 'star_0') is None, 'ja aplicado'
LEN = 3.0
def keys(g, ks, interp='linear'):
    act['animators'][g['uuid']] = dict(name=name(g), type='bone', keyframes=[dict(channel=c, uuid=U(), time=round(t,3), interpolation=interp,
        data_points=[dict(zip('xyz', v))]) for c, t, v in ks])

# 1) circulo abre girando (0 a 0,6 s)
keys(find(j['outliner'],'circle'), [('scale',0,(0,1,0)),('scale',.45,(1.08,1,1.08)),('scale',.6,(1,1,1)),('rotation',0,(0,-120,0)),('rotation',.6,(0,0,0))])
# 2) pentagrama tracado como uma caneta (0,6 a 1,9 s)
star = find(j['outliner'],'star'); plane = els[next(c for c in star['children'] if isinstance(c,str))]
j['elements'].remove(plane); star['children'].remove(plane['uuid'])
V = [(64+35*math.cos(math.pi/2+k*4*math.pi/5), 64+35*math.sin(math.pi/2+k*4*math.pi/5)) for k in range(5)]
path = [(V[i][0]+(V[(i+1)%5][0]-V[i][0])*s/40, V[i][1]+(V[(i+1)%5][1]-V[i][1])*s/40) for i in range(5) for s in range(40)]
N, STEPS = 32, 40                                 # ladrilhos de 4 texels
u0, v0, u1, v1 = plane['faces']['up']['uv']; a, b = plane['from'], plane['to']
buckets = {}
img = Image.open(io.BytesIO(base64.b64decode(j['textures'][0]['source'].split(',')[1]))).convert('RGBA')
for iz in range(N):
    for ix in range(N):
        box = (int(u0+(u1-u0)*ix/N), int(v0+(v1-v0)*iz/N), int(u0+(u1-u0)*(ix+1)/N), int(v0+(v1-v0)*(iz+1)/N))
        if img.crop(box).getchannel('A').getextrema()[1] == 0: continue      # ladrilho vazio
        cx, cz = (ix+.5)*128/N, (iz+.5)*128/N
        dist, at = min((math.hypot(cx-x, cz-y), n) for n, (x, y) in enumerate(path))
        k = min(STEPS-1, at*STEPS//len(path)) if dist < 7 else STEPS   # miolo sem traco aparece no fim
        e = json.loads(json.dumps(plane)); e['uuid'] = U(); e['name'] = f'star_tile_{ix}_{iz}'
        e['from'] = [a[0]+(b[0]-a[0])*ix/N, a[1], a[2]+(b[2]-a[2])*iz/N]; e['to'] = [a[0]+(b[0]-a[0])*(ix+1)/N, a[1], a[2]+(b[2]-a[2])*(iz+1)/N]
        e['faces']['up']['uv'] = [u0+(u1-u0)*ix/N, v0+(v1-v0)*iz/N, u0+(u1-u0)*(ix+1)/N, v0+(v1-v0)*(iz+1)/N]
        j['elements'].append(e); buckets.setdefault(k, []).append(e['uuid'])
for k in sorted(buckets):
    g = group(star, f'star_{k}', [0,0,0]); g['children'] = buckets[k]
    t = .6 + 1.25*k/STEPS
    keys(g, [('scale',0,(0,0,0)), ('scale',t,(1,1,1))], 'step')
keys(star, [('scale',0,(1,1,1)),('scale',1.9,(1,1,1)),('scale',2.05,(1.07,1,1.07)),('scale',2.2,(1,1,1))])
# 3) runas acendem (1,9 a 2,3 s)
keys(find(j['outliner'],'runes'), [('scale',0,(0,0,0)),('scale',1.85,(0,0,0)),('scale',1.86,(1.25,1,1.25)),('scale',2.3,(1,1,1)),('rotation',0,(0,90,0)),('rotation',1.86,(0,90,0)),('rotation',2.6,(0,0,0))])
# 4) chamas acendem uma a uma em volta (2,2 a 3,0 s)
flames = find(j['outliner'],'flames')
for i in range(3):
    fr = find(flames['children'], f'frame{i}'); by = {}
    for c in [c for c in fr['children'] if isinstance(c,str)]: by.setdefault(int(els[c]['name'].split('_')[1]), []).append(c)
    for k, ids in sorted(by.items()):
        piv = els[ids[0]]['origin']
        g = group(fr, f'fire_{i}_{k}', piv); g['children'] = ids
        for c in ids: fr['children'].remove(c)
        t = 2.2 + .55*k/len(by)
        keys(g, [('scale',0,(0,0,0)),('scale',t,(0,0,0)),('scale',t+.12,(1.15,1.5,1.15)),('scale',t+.25,(1,1,1))])
keys(flames, [('scale',0,(1,1,1)),('scale',2.7,(1,1,1)),('scale',3,(1,.4,1))])
keys(find(j['outliner'],'shards'), [('scale',0,(0,0,0)),('scale',3,(0,0,0))])
for i in range(3):                                # troca dos 3 quadros de fogo durante os 3 s
    keys(find(flames['children'],f'frame{i}'), [('scale', n*.1, (int(n%3==i),)*3) for n in range(31)], 'step')
act['length'] = LEN
json.dump(j, open(P,'w'), separators=(',',':'))
print('ok', len(j['elements']))
