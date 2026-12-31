"""Shadow Imp modelado do zero (unholy_summon_shadow). Usa os MESMOS ossos e copia as animacoes de unholy_summon.bbmodel."""
import math, json, uuid, random, io, base64, pathlib
from PIL import Image, ImageDraw
D = pathlib.Path(__file__).resolve().parent.parent
random.seed(23); U = lambda: str(uuid.UUID(int=random.getrandbits(128)))
src = json.load(open(D/'unholy_summon.bbmodel'))
SIZE, K = 512, 2
tex = Image.new('RGBA', (SIZE,SIZE)); d = ImageDraw.Draw(tex)
MAT = dict(skin=(54,30,32), dark=(36,20,24), rust=(88,36,28), web=(62,32,36), bone=(74,40,40), horn=(62,44,40), tip=(30,20,22), ember=(176,74,24), eye=(255,196,40), mouth=(16,6,8), claw=(200,180,220), clawtip=(196,120,255))
shelf = [0,0,0]
def alloc(w,h):
    x,y,hh = shelf
    if x+w+1 > SIZE: x,y,hh = 0,y+hh+1,0
    assert y+h <= SIZE
    shelf[:] = [x+w+1,y,max(hh,h)]; return x,y
def paint(mat,w,h,light,patch=True):
    x0,y0 = alloc(w,h)
    for y in range(0,h,2):
        for x in range(0,w,2):
            c = MAT[mat]; v = light*random.choice((.82,.92,1,1,1.08,1.18))
            if mat in ('skin','bone') and random.random() < .12: c = MAT['rust']
            if mat == 'horn' and (y//2)%3 == 0: v *= .62
            d.rectangle((x0+x,y0+y,x0+min(w,x+2)-1,y0+min(h,y+2)-1), fill=tuple(min(255,int(q*v)) for q in c)+(255,))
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
def box(g,name,x0,x1,y0,y1,z0,z1,mat,rot=None,piv=None):
    w,h,z = (max(2,round(v*K)) for v in (x1-x0,y1-y0,z1-z0))
    cube(g,name,[x0,y0,z0],[x1,y1,z1],dict(north=paint(mat,w,h,1),south=paint(mat,w,h,.85),east=paint(mat,z,h,.92),
         west=paint(mat,z,h,.92),up=paint(mat,w,z,1.25),down=paint(mat,w,z,.65)),rot,piv)
def beam(g,name,p,q,w,mat,dz=None):          # membro fino ligando dois pontos
    v = [q[i]-p[i] for i in range(3)]; L = math.sqrt(sum(a*a for a in v)); c = [(p[i]+q[i])/2 for i in range(3)]; dz = dz or w
    rot = [math.degrees(math.asin(max(-1,min(1,v[2]/L)))), 0, math.degrees(math.atan2(-v[0],v[1]))]
    box(g,name,c[0]-w/2,c[0]+w/2,c[1]-L/2-.2,c[1]+L/2+.2,c[2]-dz/2,c[2]+dz/2,mat,rot,c)
def mx(s,a,b): return (min(a*s,b*s), max(a*s,b*s))
def P(s,x,y,z): return (x*s,y,z)
SIDES = (('right',-1),('left',1))

group('imp',[0,0,0]); group('body',[0,15,1],'imp')
# ---- tronco magro: quadril, cintura fina, caixa toracica com costelas, coluna
box('body','pelvis',-2.8,2.8,13.8,16.4,-.6,2.8,'skin')
box('body','waist',-1.7,1.7,16,19.4,-.2,2.2,'dark')
box('body','chest_core',-2.6,2.6,19,25,-1,2.6,'dark')
box('body','shoulders',-4,4,23.6,25.6,-.8,2.4,'skin')
for i,(y,w) in enumerate(((19.4,2.7),(20.8,3.1),(22.2,3.4))):
    for sd,s in SIDES: box('body',f'rib_{sd}_{i}',*mx(s,.4,w),y,y+.8,-1.7,.4,'bone')
box('body','sternum',-.4,.4,19.2,24,-1.9,-1,'bone')
box('body','collar',-3.4,3.4,24,24.8,-1.5,-.6,'bone')
for i in range(8): box('body',f'vertebra_{i}',-.6,.6,15.4+i*1.25,16.2+i*1.25,2.4,3.5,'bone')
box('body','neck',-1.1,1.1,25,28,-1.4,.8,'dark')
# ---- cabeca pequena e angulosa, olhos amarelos, orelhas longas
group('head',[0,26.5,0],'body')
box('head','skull',-3.4,3.4,28,33.6,-4,1.8,'skin')
box('head','skull_top',-2.6,2.6,33.4,34.4,-3.2,1,'dark')
box('head','muzzle',-2.2,2.2,27.4,29.8,-4.8,-2,'skin')
box('head','nose',-.8,.8,29.4,30.8,-5.2,-4,'bone')
box('head','mouth',-1.7,1.7,28.3,28.7,-4.95,-4.7,'mouth')
for sd,s in SIDES:
    box('head',f'glow_eye_{sd}',*mx(s,.8,2.8),30.7,31.8,-4.25,-3.9,'eye',[0,0,13*s])
    box('head',f'pupil_{sd}',*mx(s,1.4,1.9),30.8,31.7,-4.35,-4.2,'mouth')
    box('head',f'brow_{sd}',*mx(s,.4,3.5),31.7,32.7,-4.7,-3.6,'dark',[0,0,20*s])
    box('head',f'cheekbone_{sd}',*mx(s,2.2,3.7),29,30.2,-4.3,-2,'bone',[0,0,14*s])
    for i,(x0,x1,y0,y1) in enumerate(((3.2,5,29.6,32.4),(4.8,6.4,30.8,33.2),(6.2,7.6,32,34),(7.4,8.4,33.2,34.8))):
        box('head',f'ear_{sd}_{i}',*mx(s,x0,x1),y0,y1,-1,-.2,'skin' if i%2 == 0 else 'bone')
    box('head',f'ear_in_{sd}',*mx(s,3.4,6),30.6,32,-1.2,-.9,'rust')
for i,x in enumerate((-1.2,-.4,.4,.9)): box('head',f'fang_{i}',x,x+.35,27.9,28.5,-5,-4.75,'bone')
group('jaw',[0,28,-1.5],'head')
box('jaw','jaw_main',-1.8,1.8,26.6,27.6,-4.5,-1,'dark'); box('jaw','chin',-.8,.8,25.8,26.8,-4.4,-3.2,'dark')
# chifres assimetricos como na referencia: um alto e curvo, outro curto e quebrado
for sd,s in SIDES:
    g = f'horn_{sd}'; group(g,[2*s,33.5,-1],'head')
    pts = [(1.8,33.4,-1.4),(2.6,35.6,-1.6),(2.5,37.8,-1),(2.9,39.8,0),(4,41.4,1),(5.4,42.2,1.8)] if s < 0 else [(1.8,33.4,-1.4),(2.7,35.4,-1.4),(3.1,36.8,-1)]
    for i in range(len(pts)-1):
        w = 2.1 - i*(.36 if s < 0 else .3)
        beam(g,f'{g}_{i}',P(s,*pts[i]),P(s,*pts[i+1]),w,'horn' if i < 3 else 'tip')
# ---- bracos longos ate os joelhos, dedos compridos ; pernas finas com joelho dobrado
for sd,s in SIDES:
    a = f'{sd}_arm'; f = f'{sd}_forearm'
    group(a,[4.2*s,24.6,.6],'body'); group(f,[6*s,18,1.4],a)
    box(a,f'{sd}_shoulder',*mx(s,3.2,5.4),23.2,25.6,-.6,1.8,'skin')
    beam(a,f'{sd}_upper',P(s,4.4,24,.6),P(s,6,18,1.4),1.5,'skin')
    box(f,f'{sd}_elbow',*mx(s,5.1,6.9),17.2,18.8,.6,2.4,'bone')
    box(f,f'{sd}_elbow_glow',*mx(s,6.7,7.1),17.6,18.4,1,1.8,'ember')
    beam(f,f'{sd}_lower',P(s,6,18,1.4),P(s,6.8,11.4,-.8),1.5,'skin')
    box(f,f'{sd}_hand',*mx(s,5.9,7.9),9.6,11.6,-1.9,-.1,'dark')
    for i,x in enumerate((6,6.8,7.6)):   # garras voxelizadas: dedo grosso + garra clara em 2 blocos + ponta lilas brilhante
        beam(f,f'{sd}_finger_{i}',P(s,x,9.8,-1),P(s,x+.2*(i-1),7.8,-1.7),.8,'skin')
        beam(f,f'{sd}_claw_{i}',P(s,x+.2*(i-1),7.8,-1.7),P(s,x+.25*(i-1),6.2,-2.6),.7,'claw')
        beam(f,f'{sd}_clawtip_{i}',P(s,x+.25*(i-1),6.2,-2.6),P(s,x+.3*(i-1),5.0,-3.4),.45,'clawtip')
    beam(f,f'{sd}_thumb',P(s,6,11,-1.2),P(s,5,9.4,-2.2),.8,'skin'); beam(f,f'{sd}_thumb_claw',P(s,5,9.4,-2.2),P(s,4.5,8.2,-3),.6,'claw')
    g = f'{sd}_leg'; group(g,[1.9*s,15,1],'imp')
    beam(g,f'{sd}_thigh',P(s,1.9,15,1),P(s,2.7,8.8,-1.4),1.9,'skin')
    box(g,f'{sd}_knee',*mx(s,1.8,3.6),7.9,9.6,-2.3,-.6,'bone')
    beam(g,f'{sd}_shin',P(s,2.7,8.8,-1.4),P(s,2.9,2.6,2),1.5,'dark')
    beam(g,f'{sd}_ankle',P(s,2.9,2.6,2),P(s,2.9,.8,.4),1.3,'skin')
    box(g,f'{sd}_foot',*mx(s,1.8,4),0,1.2,-1.8,1.2,'dark')
    for i,x in enumerate((1.8,2.65,3.5)): box(g,f'{sd}_toe_{i}',*mx(s,x,x+.6),0,.8,-3.2,-1.7,'tip')
    # ---- asas rasgadas
    w = f'{sd}_wing'; t = w+'_tip'
    group(w,[1.8*s,23.4,3],'body'); group(t,[8*s,28.4,4],w)
    beam(w,f'{w}_arm',P(s,1.8,23,3),P(s,5,27,3.8),1.1,'bone'); beam(w,f'{w}_arm2',P(s,5,27,3.8),P(s,8,28.4,4),.9,'bone')
    beam(t,f'{w}_thumb',P(s,8,28.4,4),P(s,8.4,30.4,3.6),.5,'tip')
    for i,end in enumerate(((13.8,25,4.2),(12,20.6,4.2),(8.6,18.8,4.2))): beam(t,f'{w}_rib_{i}',P(s,8,28.4,4),P(s,*end),.5,'bone')
    cols = ((2,21,23.4),(3,19.6,24.6),(4,21.4,25.8),(5,18.8,26.8),(6,20.6,27.2),(7,19.4,27.8),(8,18,28),(9,20.4,27.8),(10,19.6,27.4),(11,21.8,27),(12,20,26.4),(13,23,25.6),(14,22.4,24.6))
    for x,lo,hi in cols:
        g_ = w if x < 8 else t
        box(g_,f'{w}_web_{x}',*mx(s,x,x+1),lo,hi,4,4.3,'web')
        box(g_,f'{w}_rag_{x}',*mx(s,x+.25,x+.7),lo-1.1,lo,4,4.3,'web')
# ---- cauda longa e fina com ponta de flecha
prev = 'body'
pts = [(0,14.6,2.8),(0,11,6),(0,7.4,9),(0,4.4,12),(0,3.4,16)]
for i,n in enumerate('abcd'):
    g = f'imp_tail_{n}'; group(g,list(pts[i]),prev); prev = g
    beam(g,g+'_seg',pts[i],pts[i+1],1.2-i*.18,'dark')
for i,(h,z) in enumerate(((2,16),(1.5,17),(1,18),(.5,19))): box(prev,f'tail_point_{i}',-.3,.3,3.4-h,3.4+h,z,z+1.05,'bone')
buf = io.BytesIO(); tex.save(buf,'PNG'); tex.save(D/'unholy_summon_shadow.png')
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
json.dump(dict(meta=src['meta'],name='unholy_summon_shadow',resolution=dict(width=SIZE,height=SIZE),elements=elements,outliner=root,animations=anims,
    textures=[dict(name='unholy_summon_shadow.png',id='0',uuid=U(),uv_width=SIZE,uv_height=SIZE,source='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode())]),
    open(D/'unholy_summon_shadow.bbmodel','w'),separators=(',',':'))
print(len(elements),'cubos',len(anims),'animacoes', {len(a['animators']) for a in anims})
