"""Cute Imp modelado do zero (unholy_summon_cute). Usa os MESMOS ossos e copia as animacoes de unholy_summon.bbmodel."""
import json, uuid, random, io, base64, pathlib
from PIL import Image, ImageDraw
D = pathlib.Path(__file__).resolve().parent.parent
random.seed(11); U = lambda: str(uuid.UUID(int=random.getrandbits(128)))
src = json.load(open(D/'unholy_summon.bbmodel'))
SIZE, K = 512, 2
tex = Image.new('RGBA', (SIZE,SIZE)); d = ImageDraw.Draw(tex)
MAT = dict(skin=(72,14,28), dark=(48,10,22), red=(138,20,34), bright=(176,28,40), web=(128,16,32), horn=(46,32,42), brow=(30,16,26), claw=(222,206,198), glow=(255,112,24), mouth=(22,2,8), blush=(236,72,92), pad=(232,104,112))
shelf = [0,0,0]
def alloc(w,h):
    x,y,hh = shelf
    if x+w+1 > SIZE: x,y,hh = 0,y+hh+1,0
    assert y+h <= SIZE
    shelf[:] = [x+w+1,y,max(hh,h)]; return x,y
def paint(mat,w,h,light,spots=False):
    x0,y0 = alloc(w,h); c = MAT[mat]
    for y in range(0,h,2):                       # "pixels" 2x2: textura voxel em blocos
        for x in range(0,w,2):
            v = light*random.choice((.86,.94,1,1,1,1.1))*(1.08-.18*y/max(2,h))
            if spots and y > h*.35 and random.random() < .13: col = random.choice(((236,78,22),(255,126,30),(196,40,28)))
            else: col = tuple(min(255,int(q*v)) for q in c)
            d.rectangle((x0+x,y0+y,x0+min(w,x+2)-1,y0+min(h,y+2)-1), fill=col+(255,))
    return [x0,y0,x0+w,y0+h]
groups, elements, root = {}, [], []
def group(name,pivot,parent=None):
    g = dict(name=name,uuid=U(),origin=pivot,rotation=[0,0,0],children=[],isOpen=False)
    (groups[parent]['children'] if parent else root).append(g); groups[name] = g
def cube(g,name,a,b,faces,rot=None,piv=None):
    e = dict(name=name,uuid=U(),type='cube',box_uv=False,origin=piv or [(a[i]+b[i])/2 for i in range(3)],rotation=rot or [0,0,0],
             faces={k:({'uv':faces[k],'texture':0} if k in faces else {'uv':[0,0,0,0],'texture':None}) for k in 'north south east west up down'.split()})
    e['from'],e['to'] = a,b; elements.append(e); groups[g]['children'].append(e['uuid'])
def box(g,name,x0,x1,y0,y1,z0,z1,mat,rot=None,piv=None,spots=False):
    w,h,z = (max(2,round(v*K)) for v in (x1-x0,y1-y0,z1-z0))
    cube(g,name,[x0,y0,z0],[x1,y1,z1],dict(north=paint(mat,w,h,1,spots),south=paint(mat,w,h,.82,spots),east=paint(mat,z,h,.9,spots),
         west=paint(mat,z,h,.9,spots),up=paint(mat,w,z,1.25),down=paint(mat,w,z,.65)),rot,piv)
def rbox(g,name,x0,x1,y0,y1,z0,z1,mat,r=1,spots=False):      # caixa de quinas arredondadas (3 cubos cruzados)
    box(g,name+'_x',x0,x1,y0+r,y1-r,z0+r,z1-r,mat,spots=spots)
    box(g,name+'_y',x0+r,x1-r,y0,y1,z0+r,z1-r,mat,spots=spots)
    box(g,name+'_z',x0+r,x1-r,y0+r,y1-r,z0,z1,mat,spots=spots)
def mx(s,a,b): return (min(a*s,b*s), max(a*s,b*s))
SIDES = (('right',-1),('left',1))

def art(rows, pal):                              # desenho pixel a pixel
    x0,y0 = alloc(len(rows[0]),len(rows))
    for y,r in enumerate(rows):
        for x,ch in enumerate(r):
            if ch in pal: tex.putpixel((x0+x,y0+y), pal[ch])
    return [x0,y0,x0+len(rows[0]),y0+len(rows)]
PAL = {'#':(24,2,10,255),'r':(150,10,18,255),'R':(226,34,22,255),'o':(255,124,26,255),'y':(255,196,70,255),'p':(34,0,8,255),'w':(255,255,255,255)}
EYE = ["...########...",
       "..#rrrrrrrr#..",
       ".#rRRRRRRRRr#.",
       "#rRwwwpppppRr#",
       "#RwwwwppppppR#",
       "#RwwwpppppppR#",
       "#RRwppppppppR#",
       "#RRppppppppRR#",
       "#RRpppppppwoR#",
       "#RooppppppooR#",
       "#royyoooooyyr#",
       ".#royyyyyyor#.",
       "..#rrrrrrrr#..",
       "...########..."]
group('imp',[0,0,0]); group('body',[0,6,1],'imp')
# ---- corpo pequeno e compacto
rbox('body','torso',-4.4,4.4,2.8,9.8,-2.8,5.4,'skin',1.1,spots=True)
box('body','rump',-3.5,3.5,2.5,7.5,4,6.5,'dark',spots=True)
box('body','chest',-3,3,3.5,8.5,-3.6,-2.4,'red')
for i,(x0,x1,y0,y1) in enumerate(((-1.8,-.4,6,7),(.5,1.9,6,7),(-1.2,1.2,4.4,5.2))): box('body',f'glow_belly_{i}',x0,x1,y0,y1,-3.75,-3.55,'glow')
for i,(y,z) in enumerate(((9,5.4),(7,6.4))): box('body',f'back_spike_{i}',-.6,.6,y,y+1.2,z,z+1,'horn')
# ---- ETAPA 1/3: cabeca grande, arredondada em degraus, e rosto
group('head',[0,9.5,0],'body')
rbox('head','skull',-7,7,9.8,18.4,-7,3.4,'skin',1.2)
box('head','skull_round_side',-8,8,11.5,16.5,-5.5,1.5,'skin')
box('head','skull_top',-6,6,18,19.5,-6,2,'skin'); box('head','skull_crown',-4,4,19.5,20.5,-5,1,'dark')
box('head','skull_back',-6,6,11,17,3,4.3,'dark'); box('head','skull_under',-6,6,8.8,10,-6.4,2,'dark')
box('head','face_rim',-6,6,16.4,18,-7.6,-7,'dark')
box('head','glow_mark',-.7,.7,16.6,19,-7.9,-7.5,'glow'); box('head','glow_mark_dot',-.5,.5,15.3,16.1,-7.4,-7,'glow')
for side,s in SIDES:
    f = art(EYE, PAL)
    x0,x1 = mx(s,1.1,6.7)
    cube('head',f'glow_eye_{side}',[x0,10.8,-7.45],[x1,16.2,-6],dict(north=f,up=paint('brow',8,2,1),east=paint('brow',2,8,1),west=paint('brow',2,8,1),down=paint('brow',8,2,1)))
    piv = [3.9*s,16,-7.6]                        # sobrancelha brava: baixa no meio, alta por fora
    box('head',f'brow_{side}',*mx(s,.9,6.9),16.3,17.2,-8,-7,'brow',[0,0,9*s],piv)
    rbox('head',f'cheek_{side}',*mx(s,4.6,8.2),9,11.8,-7.2,-3.5,'skin',.7)
    box('head',f'blush_{side}',*mx(s,5.2,7.2),9.9,10.9,-7.45,-7.1,'blush')
    box('head',f'tuft_{side}',*mx(s,7.8,9),12,13.2,-4,-2,'dark'); box('head',f'tuft_tip_{side}',*mx(s,8.8,9.8),12.4,13,-3.5,-2.4,'red')
# focinho curto + boquinha
rbox('head','snout',-2.6,2.6,9.9,12.5,-9.4,-6.6,'red',.5); box('head','snout_top',-1.8,1.8,12.4,13.2,-8.8,-7,'red')
for s in (-1,1): box('head','nostril',*mx(s,.6,1.4),11.2,11.9,-9.5,-9.35,'mouth')
box('head','mouth_line',-2,2,9.5,10.1,-9,-7,'mouth')
for s in (-1,1): box('head','tiny_fang',*mx(s,1,1.6),9.5,10.2,-9.15,-8.85,'claw')
for sg in (-1,1): box('head','smile_corner',*mx(sg,1.9,2.6),9.9,10.5,-9.05,-8.6,'mouth')
box('head','nose_shine',-1.6,-.6,12.1,12.5,-9.55,-9.35,'bright')
group('jaw',[0,9.6,-6],'head')
box('jaw','chin',-2.2,2.2,8.5,9.6,-8.8,-6,'red')
# chifres grossos, curvados (degraus de voxel como na referencia)
for side,s in SIDES:
    g = f'horn_{side}'; group(g,[4.5*s,19,-2],'head')
    pts = [(5,19,1.8),(6.3,21,1.65),(7,23,1.4),(6.6,24.8,1.1),(5.4,26,.8),(3.9,26.6,.45)]
    n = 0
    for (x0,y0,w0),(x1,y1,w1) in zip(pts,pts[1:]):
        for q in range(3):
            k = q/3; x,y,w = x0+(x1-x0)*k, y0+(y1-y0)*k, w0+(w1-w0)*k
            box(g,f'{g}_{n}',*mx(s,x-w,x+w),y-.7,y+.7,-2.4-w*.85,-2.4+w*.85,'horn' if n%2 == 0 else 'brow'); n += 1
# ---- ETAPA 2: asas, patas e cauda
for side,s in SIDES:
    w = f'{side}_wing'; t = w+'_tip'
    group(w,[3*s,9,4.6],'body'); group(t,[10*s,15,4.8],w)
    for i,(a,b,y0,y1) in enumerate(((3,5,8.2,10.6),(4.6,6.8,9.6,12),(6.4,8.6,11,13.6),(8.2,10.6,13,15.8))): box(w,f'{w}_bone_{i}',*mx(s,a,b),y0,y1,4.2,5.4,'bright')
    for i,(a,b,y0,y1) in enumerate(((10.2,12,14.6,16.8),(11.8,13.8,15.6,17.6),(13.6,15.4,16.4,18),(15.2,16.4,17,19.2))): box(t,f'{t}_bone_{i}',*mx(s,a,b),y0,y1,4.2,5.4,'bright' if i < 3 else 'claw')
    # membrana em colunas: borda de baixo recortada em pontas
    for x,lo,hi in ((4,7,9),(5,6,10),(6,5.5,11),(7,6.5,11.5),(8,8,12.5),(9,7,13.5),(10,5,14.8),(11,6.5,15),(12,8.5,16),(13,10,16),(14,8.5,16.6),(15,11,17)):
        box(w if x < 10 else t,f'{w}_web_{x}',*mx(s,x,x+1),lo,hi,4.55,5.05,'web' if x%3 else 'red')
    for r,(ex,ey) in enumerate(((7,6),(10.5,5.2),(14,9))):          # dedos da asa
        for q in range(1,7):
            x = 10+(ex-10)*q/7; y = 14.5+(ey-14.5)*q/7
            box(w if x < 10 else t,f'{w}_finger_{r}_{q}',*mx(s,x-.45,x+.45),y-.7,y+.7,5,5.5,'bright')
    # pata dianteira curta e gordinha
    a = f'{side}_arm'; f = f'{side}_forearm'
    group(a,[3.8*s,8,-2.5],'body'); group(f,[4.2*s,4.5,-3],a)
    box(a,f'{side}_upper',*mx(s,2.4,6),4.2,8.6,-4.4,-1,'skin',spots=True)
    box(f,f'{side}_lower',*mx(s,2.6,6),1.8,4.6,-5,-1.8,'dark',spots=True)
    rbox(f,f'{side}_paw',*mx(s,1.9,6.9),0,2.9,-6.9,-1.7,'bright',.6)
    box(f,f'{side}_paw_top',*mx(s,2.6,6.2),2.6,3.2,-6,-3,'red')
    for i,x in enumerate((2.2,3.8,5.4)):
        rbox(f,f'{side}_claw_{i}',*mx(s,x,x+1.3),0,1.6,-8.1,-6.6,'claw',.3)
        box(f,f'{side}_bean_{i}',*mx(s,x+.3,x+1),2.9,3.1,-6.2,-5.4,'pad')
    g = f'{side}_leg'; group(g,[4.5*s,5,3.5],'imp')
    rbox(g,f'{side}_thigh',*mx(s,3.2,7.8),1.8,6.8,.6,6.4,'skin',1,spots=True)
    rbox(g,f'{side}_foot',*mx(s,3.9,8),0,2.6,-.2,5.2,'red',.5)
    for i,x in enumerate((4.2,5.4,6.6)): box(g,f'{side}_toe_{i}',*mx(s,x,x+.9),0,1.1,-1,.1,'claw')
prev = 'body'
for n,piv,boxes in (('a',[0,4.5,6],[(1.4,3.4,5.6,6,8.5),(1.3,3,5,8,10)]), ('b',[0,4,10],[(1.2,2.8,4.6,9.6,11.8),(1.1,3,4.8,11.4,13.2)]),
                    ('c',[0,4,13],[(1,3.8,5.6,12.6,14.2),(.9,4.8,6.6,13.6,15)]), ('d',[0,6,14.5],[(.8,6,8,14,15.2),(.7,7.4,9,13.6,14.6)])):
    g = f'imp_tail_{n}'; group(g,piv,prev); prev = g
    for i,(t,y0,y1,z0,z1) in enumerate(boxes): box(g,f'{g}_{i}',-t,t,y0,y1,z0,z1,'skin' if i == 0 else 'red')
for i,(x0,x1,y0,y1) in enumerate(((-.7,.7,8.8,9.8),(-1.6,1.6,9.6,10.6),(-2.4,2.4,10.4,11.8),(-2.4,-.4,11.6,12.6),(.4,2.4,11.6,12.6))):
    box(prev,f'tail_point_{i}',x0,x1,y0,y1,13.5,14.9,'bright')

def adjust(node, up):
    n = node['name']
    if 'arm' in n and 'forearm' not in n: up = 2
    if 'forearm' in n: up = 0
    if n == 'body': up = 2
    if n.endswith('_leg'): up = 0
    def move(q):
        q = list(q)
        if n.startswith('horn_'):
            sg = -1 if n.endswith('right') else 1
            q = [4.5*sg + (q[0]-4.5*sg)*1.25, 19 + (q[1]-19)*1.25, -2.4 + (q[2]+2.4)*1.15]
        if '_wing' in n: q = [q[0]*.9, 9 + (q[1]-9)*.9, q[2]]
        return [round(q[0],3), round(q[1]+up,3), q[2]]
    node['origin'] = move(node['origin'])
    for c in node['children']:
        if isinstance(c,str):
            e = next(e for e in elements if e['uuid'] == c)
            for k in ('from','to','origin'): e[k] = move(e[k])
            if 'forearm' in n and e['name'].endswith('_lower'): e['to'][1] = 6.8
        else: adjust(c, up)
for g in root: adjust(g, 0)
buf = io.BytesIO(); tex.save(buf,'PNG'); tex.save(D/'unholy_summon_cute.png')
old = {}
def idx(n):
    if isinstance(n,dict):
        old[n['uuid']] = n.get('name')
        for c in n['children']: idx(c)
for n in src['outliner']: idx(n)
for g in src.get('groups',[]): old[g['uuid']] = g['name']
anims = json.loads(json.dumps(src['animations']))
for an in anims:
    an['animators'] = {groups[v.get('name') or old[k]]['uuid']: v for k,v in an['animators'].items() if (v.get('name') or old[k]) in groups}
json.dump(dict(meta=src['meta'],name='unholy_summon_cute',resolution=dict(width=SIZE,height=SIZE),elements=elements,outliner=root,animations=anims,
    textures=[dict(name='unholy_summon_cute.png',id='0',uuid=U(),uv_width=SIZE,uv_height=SIZE,source='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode())]),
    open(D/'unholy_summon_cute.bbmodel','w'),separators=(',',':'))
print(len(elements),'cubos',len(anims),'animacoes', {len(a['animators']) for a in anims})

import runpy; runpy.run_path(str(D/"scripts"/"animar_imp_fofo.py"))   # reaplica as animacoes proprias
