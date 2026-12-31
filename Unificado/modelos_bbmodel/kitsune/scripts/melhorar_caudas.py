#!/usr/bin/env python3
"""Kitsune: melhora as 9 caudas do kitsune.bbmodel SEM mexer em nomes, pivos, grupos ou animacao.
- textura 4x (256x512, uv 64x128): pelos em fios, gradiente creme -> rosado -> carmim, sombreado por face, pontas luminosas
- modelo: nao muda (remove aneis/espinhos de versoes anteriores).
Pode rodar de novo (remove o que adicionou antes)."""
import base64, io, json, pathlib, random, uuid, copy, math
from PIL import Image
HERE = pathlib.Path(__file__).resolve().parent; OUT = HERE.parent
random.seed(11)
S = 4
KINDS = {'seg1': (3,3,5), 'seg2': (4,4,5), 'seg3': (4,4,5), 'tip': (3,3,4), 'cap': (2,2,2), 'ruff': (5,5,1), 'spike': (1,1,2)}
place, x, y, rowh = {}, 0, 0, 0
for k,(w,h,d) in KINDS.items():
    fw, fh = 2*d+2*w, d+h
    if x+fw > 64: x, y, rowh = 0, y+rowh, 0
    place[k] = (x,y); x += fw; rowh = max(rowh,fh)
def rects(kind):
    w,h,d = KINDS[kind]; u,v = place[kind]; r = lambda a,b,cw,ch: [a,b,a+cw,b+ch]
    return {'north': r(u+d,v+d,w,h), 'south': r(u+2*d+w,v+d,w,h), 'east': r(u,v+d,d,h), 'west': r(u+d+w,v+d,d,h), 'up': r(u+d,v,w,d), 'down': r(u+d+w,v,w,d)}
# ---------------- textura ----------------
CREAM = [(255,248,233),(250,238,216),(243,228,200),(233,214,184)]; BLUSH = (246,178,176)
CRIM = [(238,82,104),(214,40,70),(186,28,58),(150,18,44)]
SHADE = {'up': 1.0, 'east': .93, 'west': .93, 'north': .9, 'south': .96, 'down': .78}
GP = {'seg1': 0, 'seg2': 1, 'seg3': 2, 'tip': 3, 'cap': 3.85, 'ruff': 1.55, 'spike': 3.95}
def mix(a,b,t): return tuple(a[i]*(1-t)+b[i]*t for i in range(3))
def sj(kind, k): return ((hash((kind, k)) & 255)/255.0 - .5)                   # sorteio fixo por fio (-0.5..0.5)
def color(kind, t, cross, face):
    """Pelo em fios: cada fio (3 px) tem brilho e ponto de transicao proprios; sulco escuro entre fios; ponta mais clara; degrade creme -> rosado -> carmim."""
    k = cross//3; gap = (cross % 3 == 0)
    g = GP[kind] + t*(.12 if kind in ('cap','spike') else 1) + sj('o', k)*.16     # transicao desfiada (cada fio muda num ponto)
    if g < 2.55: c = mix(CREAM[0], CREAM[1], .5+sj('c', k))
    elif g < 3.0: c = mix(CREAM[0], BLUSH, (g-2.55)/.45)
    elif g < 3.25: c = mix(BLUSH, CRIM[1], (g-3.0)/.25)
    else: c = mix(CRIM[1], CRIM[0], max(0, g-3.6)/.4) if g > 3.6 else CRIM[1]
    v = SHADE[face]*(0.93 if gap else 1.0)*(1+sj('b', k)*.07)
    if kind not in ('cap','spike') and t > .8: v *= 1.05                              # pontinha do fio mais clara
    return tuple(max(0,min(255,int(q*v))) for q in c)
tex = Image.new('RGBA',(64*S,128*S),(0,0,0,0)); px = tex.load()
for kind in KINDS:
    for face,(a0,b0,a1,b1) in rects(kind).items():
        X0,Y0,X1,Y1 = a0*S,b0*S,a1*S,b1*S; Wd,Ht = X1-X0,Y1-Y0
        for j in range(Ht):
            for i in range(Wd):
                fa,fb = (i+.5)/Wd,(j+.5)/Ht
                t = {'north':0,'south':1,'east':fa,'west':1-fa,'up':fb,'down':fb}[face]
                cross = i if face in ('up','down') else j
                c = color(kind,t,cross,face)
                px[X0+i,Y0+j] = c+(255,)
tex.save(OUT/'kitsune_caudas.png')
# ---------------- modelo ----------------
p = OUT/'kitsune.bbmodel'; m = json.load(open(p,encoding='utf-8'))
m['elements'] = [e for e in m['elements'] if not any(s in e['name'] for s in ('_ruff','_spike'))]
els = {e['name']: e for e in m['elements']}; gmap = {g['name']: g for g in m['groups']}
def outl(name):
    res = []
    def walk(o):
        for n in o:
            if isinstance(n,dict):
                if n.get('uuid') == gmap[name]['uuid']: res.append(n)
                walk(n.get('children',[]))
    walk(m['outliner']); return res[0]
def add(group, name, kind, c, size):
    base = els['fur_tail_1_seg1_fur']; e = copy.deepcopy(base)
    e['name'] = name; e['uuid'] = str(uuid.UUID(int=random.getrandbits(128)))
    e['from'] = [round(c[i]-size[i]/2,3) for i in range(3)]; e['to'] = [round(c[i]+size[i]/2,3) for i in range(3)]; e['origin'] = [round(v,3) for v in c]
    e['uv_offset'] = list(place[kind]); e['box_uv'] = True
    for f,uv in rects(kind).items(): e['faces'][f]['uv'] = uv
    m['elements'].append(e); outl(group)['children'].append(e['uuid'])
for t in m['textures']:
    if t['name'] == 'kitsune_caudas.png':
        b = io.BytesIO(); tex.save(b,'PNG'); t['source'] = 'data:image/png;base64,'+base64.b64encode(b.getvalue()).decode(); t['width'],t['height'] = 64*S,128*S
json.dump(m,open(p,'w',encoding='utf-8'),ensure_ascii=False,separators=(',',':'))
print('ok', len(m['elements']), 'cubos')
