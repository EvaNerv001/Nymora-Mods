"""Foguinhos do Reflexo Fantasma (Mini Kitsune): chamas 2D em pixel art animadas (4 quadros, planos cruzados), no lugar das cruzes estaticas.
Parte sempre de phantom_fox_fx.orig.json (copia do original), entao pode rodar de novo sem acumular."""
import json, io, base64, math, uuid, random, shutil, pathlib
from PIL import Image
D = pathlib.Path(__file__).resolve().parent.parent
src, orig = D/'phantom_fox_fx.bbmodel', D/'phantom_fox_fx.orig.json'
if not orig.exists(): shutil.copy(src, orig)
j = json.load(open(orig)); rnd = random.Random(5); U = lambda: str(uuid.UUID(int=rnd.getrandbits(128)))
# paleta nas linhas livres da textura (y=240 ciano, y=241 rosa): base, meio, brilho, nucleo
t = j['textures'][0]; im = Image.open(io.BytesIO(base64.b64decode(t['source'].split(',')[1]))).convert('RGBA'); px = im.load()
PAL = {0: [(52,150,214,205),(96,220,255,225),(170,245,255,235),(255,255,255,255)], 1: [(214,56,92,205),(255,112,112,225),(255,176,168,235),(255,255,255,255)]}
for row,cols in PAL.items():
    for x,c in enumerate(cols): px[x,240+row] = c
buf = io.BytesIO(); im.save(buf,'PNG'); t['source'] = 'data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode()
old = {'p54','p55','p56','p57','p58','p59'}; gone = {e['uuid'] for e in j['elements'] if e['name'] in old}
j['elements'] = [e for e in j['elements'] if e['uuid'] not in gone]
fires = {}
def walk(n):
    if isinstance(n,dict):
        n['children'] = [c for c in n['children'] if not (isinstance(c,str) and c in gone)]
        if n['name'] in ('q_f0','q_f1','q_f2'): fires[n['name']] = n
        for c in n['children']: walk(c)
for n in j['outliner']: walk(n)
Q = .65; WIDTHS = [3,5,7,7,7,6,6,5,4,3,2,1]; frames = {}
def cube(name,x0,x1,y0,y1,z0,z1,row,idx):
    face = {'uv':[idx,240+row,idx+1,241+row],'texture':0}
    e = dict(name='glow_'+name,uuid=U(),type='cube',box_uv=False,origin=[(x0+x1)/2,(y0+y1)/2,(z0+z1)/2],rotation=[0,0,0],faces={k:dict(face) for k in ('north','south','east','west','up','down')})
    e['from'],e['to'] = [x0,y0,z0],[x1,y1,z1]; j['elements'].append(e); return e['uuid']
for fi,gn in enumerate(('q_f0','q_f1','q_f2')):
    g = fires[gn]; ox,oy,oz = g['origin']; row = 1 if fi == 2 else 0; g['children'] = [c for c in g['children'] if not isinstance(c,str)]; frames[gn] = []
    for fk in range(4):
        fg = dict(name=f'{gn}_a{fk}',uuid=U(),origin=[ox,oy,oz],rotation=[0,0,0],children=[]); g['children'].append(fg); frames[gn].append(fg)
        R = 12+(fk%2)
        for r in range(R):
            wd = max(1,WIDTHS[min(r,11)]+int(round(math.sin(r*.9+fk*1.6+fi))));
            if r == R-1: wd = 1
            lean = int(round(1.3*math.sin(r*.35+fk*1.57+fi)*r/11))
            for k in range(wd):
                ci = k-(wd-1)/2+lean*.5; edge = k in (0,wd-1)
                idx = 3 if (not edge and 2 <= r <= R-5 and abs(ci-lean*.5) < .6) else (2 if (r >= R*.62 or (edge and r > 3)) else (0 if r < 2 else 1))
                y0 = oy+r*Q
                fg['children'].append(cube(f'{gn}_{fk}_a_{r}_{k}',ox+(ci-.5)*Q,ox+(ci+.5)*Q,y0,y0+Q,oz-.08,oz+.08,row,idx))
                fg['children'].append(cube(f'{gn}_{fk}_b_{r}_{k}',ox-.08,ox+.08,y0,y0+Q,oz+(ci-.5)*Q,oz+(ci+.5)*Q,row,idx))
        for em in range(3):   # fagulhas soltas acima da chama
            ex = ((em*41+fk*17+fi*7)%9-4)*.35; ez = ((em*29+fk*13)%7-3)*.3; ey = oy+(R+1+em*2+fk%2)*Q
            fg['children'].append(cube(f'{gn}_{fk}_em_{em}',ox+ex-.18,ox+ex+.18,ey,ey+.36,oz+ez-.18,oz+ez+.18,row,2+em%2))
# animacao 2D: so um quadro visivel por vez (escala 0/1), defasado entre os 3 foguinhos
for an in j['animations']:
    L = an['length']; n = max(4,int(round(L/.12/4))*4); st = L/n
    for fi,gn in enumerate(('q_f0','q_f1','q_f2')):
        for fk,fg in enumerate(frames[gn]):
            ks = []
            for i in range(n):
                v = int((i+fi)%4 == fk)
                ks += [dict(channel='scale',uuid=U(),time=round(i*st,3),interpolation='linear',data_points=[dict(x=v,y=v,z=v)]),dict(channel='scale',uuid=U(),time=round((i+1)*st-.001,3),interpolation='linear',data_points=[dict(x=v,y=v,z=v)])]
            an['animators'][fg['uuid']] = dict(name=fg['name'],type='bone',keyframes=ks)
json.dump(j,open(src,'w'),separators=(',',':'))
print('foguinhos:',sum(len(g['children']) for g in fires.values()),'quadros,',len(j['elements']),'cubos')
