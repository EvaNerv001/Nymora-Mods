"""Guerreiro Infernal (diabrete ORIGINAL) niveis 2 e 3 - refeito do zero seguindo a vista explodida: blocos grandes e limpos
(cabeca cubica, tronco, bracos e pernas em bloco, maos de cubo + dedos de 1 bloco). Mesmos ossos do original; animacoes copiadas dele."""
import json, uuid, math, random, io, base64, pathlib
from PIL import Image, ImageDraw
D = pathlib.Path(__file__).resolve().parent.parent
U = lambda: str(uuid.uuid4())
K, SZ = 1.5, 1024
BASE = dict(eye=(255,206,60), mouth=(24,6,10), claw=(244,226,184), fang=(240,230,206), tip=(255,146,40), trim=(240,160,48))
LV = {2: dict(skin=(176,40,36), skin2=(128,28,32), armor=(92,48,40), armor2=(66,34,34), cloth=(110,64,40), horn=(44,34,38), wing=(236,112,34), wbone=(104,28,34), vein=(255,140,40)),
      3: dict(skin=(64,52,58), skin2=(44,36,42), armor=(70,60,66), armor2=(46,38,44), cloth=(78,46,40), horn=(38,32,36), wing=(246,116,30), wbone=(62,34,38), vein=(255,126,30))}
SC = {2: (1.0, 1.0, 1.0), 3: (1.3, 1.24, 1.3)}

class Model:
    def __init__(s, lv):
        random.seed(70+lv); s.lv = lv; s.kw, s.kh, s.kd = SC[lv]; s.mat = {**BASE, **LV[lv]}
        s.tex = Image.new('RGBA', (SZ, SZ)); s.px = s.tex.load(); s.shelf = [0,0,0]; s.el, s.G, s.root = [], {}, []
    def T(s, p): return [round(p[0]*s.kw,3), round(p[1]*s.kh,3), round(p[2]*s.kd,3)]
    def alloc(s, w, h):
        x, y, hh = s.shelf
        if x+w+1 > SZ: x, y, hh = 0, y+hh+1, 0
        assert y+h <= SZ, 'atlas cheio'
        s.shelf = [x+w+1, y, max(hh,h)]; return x, y
    def put(s, x, y, c): s.px[x, y] = tuple(max(0,min(255,int(v))) for v in c)+(255,)
    def paint(s, mat, w, h, light, art=None):
        """pixel art real: base com ruido, quina clara em cima/esquerda e escura embaixo/direita, veias nas peles, rebites nas armaduras."""
        x0, y0 = s.alloc(w, h); c = s.mat[mat]; skin = mat in ('skin','skin2'); armor = mat.startswith('armor')
        for j in range(h):
            for i in range(w):
                v = light*(1.12-.26*j/max(1,h-1))*random.choice((.92,.96,1,1,1.05,1.1))
                if w > 3 and h > 3:
                    if j == 0 or i == 0: v *= 1.16
                    elif j == h-1 or i == w-1: v *= .78
                s.put(x0+i, y0+j, [q*v for q in c])
        if skin and w >= 5 and h >= 5:
            for _ in range(max(1, w*h//40)):
                x, y = random.randrange(1,w-1), random.randrange(0,h-2)
                for _ in range(random.randint(2,4)):
                    s.put(x0+x, y0+y, s.mat['vein']); y += 1; x = max(1, min(w-2, x+random.choice((-1,0,0,1))))
        if armor and w >= 7 and h >= 7:
            for rx, ry in ((1,1),(w-2,1),(1,h-2),(w-2,h-2)): s.put(x0+rx, y0+ry, [q*1.55 for q in c])
        if art: art(x0, y0, w, h)
        return [x0,y0,x0+w,y0+h]
    def group(s, name, pivot, parent=None):
        g = dict(name=name, uuid=U(), origin=s.T(pivot), rotation=[0,0,0], children=[], isOpen=False)
        (s.G[parent]['children'] if parent else s.root).append(g); s.G[name] = g
    def box(s, g, name, x0,x1, y0,y1, z0,z1, mat, rot=None, piv=None, art=None):
        a, b = s.T((x0,y0,z0)), s.T((x1,y1,z1))
        w, h, z = (max(2, round(abs(b[i]-a[i])*K)) for i in range(3))
        f = dict(north=s.paint(mat,w,h,1,art), south=s.paint(mat,w,h,.82), east=s.paint(mat,z,h,.92), west=s.paint(mat,z,h,.92), up=s.paint(mat,w,z,1.22), down=s.paint(mat,w,z,.6))
        c = s.T(piv) if piv else [(a[i]+b[i])/2 for i in range(3)]
        e = dict(name=name, uuid=U(), type='cube', box_uv=False, origin=c, rotation=rot or [0,0,0], faces={k: {'uv': v, 'texture': 0} for k, v in f.items()})
        e['from'] = [min(a[i],b[i]) for i in range(3)]; e['to'] = [max(a[i],b[i]) for i in range(3)]
        s.el.append(e); s.G[g]['children'].append(e['uuid'])
    def beam(s, g, name, p, q, w, mat, dz=None):
        v = [q[i]-p[i] for i in range(3)]; L = math.sqrt(sum(a*a for a in v)) or 1; c = [(p[i]+q[i])/2 for i in range(3)]; dz = dz or w
        rot = [math.degrees(math.asin(max(-1,min(1,v[2]/L)))), 0, math.degrees(math.atan2(-v[0], v[1]))]
        s.box(g, name, c[0]-w/2, c[0]+w/2, c[1]-L/2-.2, c[1]+L/2+.2, c[2]-dz/2, c[2]+dz/2, mat, rot, c)

def mir(sg, a, b): return (min(a*sg,b*sg), max(a*sg,b*sg))

def eye_art(sg):
    def art(x0, y0, w, h):                      # olho: fundo amarelo, pupila escura, brilho
        m = ART_M
        for j in range(h):
            for i in range(w): m.put(x0+i, y0+j, (255,214,70) if j < h-1 else (230,120,30))
        for j in range(1,h-1):
            for i in range(w//3, w-w//3): m.put(x0+i, y0+j, (40,6,10))
        m.put(x0+(1 if sg < 0 else w-2), y0+1, (255,255,235))
    return art
def pec_art(x0, y0, w, h):                      # sulco entre os musculos
    for j in range(h): ART_M.put(x0+w-1, y0+j, (60,10,16))
def abs_art(x0, y0, w, h):
    for i in range(w): ART_M.put(x0+i, y0+h-1, (60,10,16))
ART_M = None

def build(lv):
    global ART_M
    m = Model(lv); ART_M = m; B, BM = m.box, m.beam; L3 = lv == 3; sk = 'skin2' if L3 else 'skin'
    m.group('imp', [0,0,0]); m.group('body', [0,15,0], 'imp')
    # ================= PERNAS (blocos grossos + botas com garras) =================
    for sg, sd in ((-1,'right'),(1,'left')):
        X = lambda a, b, sg=sg: mir(sg, a, b); g = f'{sd}_leg'; m.group(g, [sg*3,15,0], 'imp')
        B(g,f'thigh_{sd}',*X(.3,5.7),9.4,16,-3,3,sk); B(g,f'shin_{sd}',*X(.7,5.3),3,9.4,-2.6,2.6,'skin2')
        B(g,f'knee_pad_{sd}',*X(.2,5.8),8,10.8,-4.2,-2.8,'armor'); BM(g,f'knee_spike_{sd}',(sg*3,9.4,-4),(sg*3,9.8,-6.8 if not L3 else -7.6),1.5 if not L3 else 2,'armor2')
        B(g,f'boot_cuff_{sd}',*X(.2,5.8),5.2,7.6,-3.2,3.2,'armor'); B(g,f'boot_trim_{sd}',*X(.1,5.9),7.4,8.1,-3.3,3.3,'trim')
        if L3: B(g,f'greave_{sd}',*X(.4,5.6),3.2,8.6,-3.6,-2.6,'armor')
        B(g,f'foot_{sd}',*X(.3,5.7),0,3.2,-3.4,3.4,'armor2' if L3 else 'skin2')
        for i in range(3):
            xa = .5+i*1.65; B(g,f'toe_{sd}_{i}',*X(xa,xa+1.45),0,2,-6.2,-3.3,'armor2' if L3 else 'skin2'); B(g,f'toe_claw_{sd}_{i}',*X(xa+.1,xa+1.35),0,1,-7.8,-6.1,'claw')
        BM(g,f'heel_{sd}',(sg*3,1.4,3.4),(sg*3,2.4,6),1.5,'claw')
    # ================= TRONCO =================
    B('body','pelvis',-5.2,5.2,14.6,19.2,-3.2,3.4,'skin2')
    B('body','belt',-5.7,5.7,18,20.4,-3.9,3.9,'armor'); B('body','belt_buckle',-1.9,1.9,18.2,20.2,-4.6,-3.9,'trim'); B('body','glow_belt_gem',-.8,.8,18.8,19.8,-4.9,-4.6,'tip')
    for sg in (-1,1):
        for i in range(2): B('body',f'belt_stud_{sg}_{i}',*mir(sg,2.8+i*1.5,3.8+i*1.5),18.6,19.8,-4.3,-3.8,'armor2')
    if L3:
        for i,(x0,x1,y0) in enumerate(((-4.6,-1.6,10),(-1.5,1.5,8.6),(1.6,4.6,10))): B('body',f'skirt_{i}',x0,x1,y0,18,-4.6,-3.9,'armor2'); B('body',f'skirt_trim_{i}',x0,x1,y0,y0+.9,-4.7,-3.8,'trim')
        for sg in (-1,1): B('body',f'hip_plate_{sg}',*mir(sg,5.4,7.2),11,19,-3.4,3.4,'armor')
    else:
        for i,(x0,x1,y0) in enumerate(((-3.2,-1.1,10.4),(-1,1,9),(1.1,3.2,10.4))): B('body',f'loin_{i}',x0,x1,y0,18,-4.4,-3.8,'cloth'); B('body',f'loin_tip_{i}',x0,x1,y0,y0+.9,-4.5,-3.7,'trim')
        B('body','loin_back',-2.6,2.6,10.6,18,3.4,4,'cloth')
    for r,(y0,y1) in enumerate(((20.6,23.4),(23.4,26.2))):
        for sg in (-1,1): B('body',f'abs_{r}_{sg}',*mir(sg,.2,3),y0,y1,-4.6,-3.2,'skin' if not L3 else 'armor2',art=abs_art)
    for sg in (-1,1): B('body',f'oblique_{sg}',*mir(sg,3.1,5.6),20.4,27,-3.2,3.2,'skin2')
    B('body','chest',-6.2,6.2,26,33,-3.6,3.6,'skin2')
    for sg in (-1,1): B('body',f'pec_{sg}',*mir(sg,.1,6),26.8,32.6,-5.4,-3.5,sk,art=pec_art if sg < 0 else None)
    B('body','clavicle',-6.2,6.2,32.4,34.2,-3.2,2.8,'skin2'); B('body','back',-6.6,6.6,21,33,3.4,6,'skin2'); B('body','neck',-2.8,2.8,33.6,36.4,-2.6,2.6,'skin2')
    for i,(y,h) in enumerate(((31,2),(27.6,1.8),(24.2,1.6),(21,1.4))): B('body',f'spine_{i}',-.7,.7,y,y+h,5.8,5.8+h*.9,'armor2',[30,0,0])
    if L3:
        B('body','chest_plate',-6,6,26.4,33.2,-6.4,-5.4,'armor'); B('body','chest_trim_top',-6.2,6.2,33,34,-6.5,-5.3,'trim'); B('body','chest_trim_low',-6.2,6.2,25.8,26.6,-6.5,-5.3,'trim')
        B('body','glow_chest_core',-1.5,1.5,28.2,31.4,-6.9,-6.4,'tip'); B('body','core_frame',-2.2,2.2,27.6,32,-6.6,-6.4,'armor2')
        B('body','back_plate',-6.2,6.2,23,33.2,6,7,'armor'); B('body','glow_back_seam',-.4,.4,23,33.2,7,7.2,'tip'); B('body','gorget',-4.2,4.2,33,35.4,-3.8,3.6,'armor')
    # ================= CABEÇA CÚBICA =================
    m.group('head', [0,35,-.5], 'body')
    B('head','skull',-4.9,4.9,35,44.4,-5.5,4.2,sk); B('head','skull_top',-4,4,44.4,45.2,-4.4,3,'skin2')
    B('head','brow',-5.1,5.1,40.2,41.8,-6.3,-5.3,'armor2' if L3 else 'skin2')
    for sg in (-1,1): B('head',f'brow_angry_{sg}',*mir(sg,.2,4.9),41,42.3,-6.7,-5.6,'armor2',[0,0,16*sg])
    B('head','snout',-2.8,2.8,36.4,39.8,-8,-5.3,'skin2'); B('head','nose',-1.1,1.1,38.6,40.2,-8.6,-7.9,'armor2')
    for sg in (-1,1): B('head',f'nostril_{sg}',*mir(sg,.35,.95),38.8,39.4,-8.7,-8.55,'mouth')
    for sg, sd in ((-1,'right'),(1,'left')):
        m.group(f'lid_{sd}', [sg*2.7,39.2,-5.7], 'head'); B(f'lid_{sd}',f'glow_eye_{sd}',*mir(sg,1,4.3),38,40.4,-6.1,-5.5,'eye',art=eye_art(sg))
        B('head',f'cheek_{sd}',*mir(sg,4.7,5.9),36.2,40.6,-4.6,2.2,'skin2')
        for i,(a,b,y0,y1) in enumerate(((4.8,7.4,38.8,41),(7.2,9.2,39.4,41),(9,10.8,40,41.2))): B('head',f'lobe_{sd}_{i}',*mir(sg,a,b),y0,y1,-1.8,-.6,'skin2' if i < 2 else 'armor2')
        if L3: B('head',f'helm_cheek_{sd}',*mir(sg,5,6.3),35.2,42.4,-5.8,3.2,'armor')
        m.group(f'horn_{sd}', [sg*3.8,43.6,-.8], 'head')
        pts = [(3.8,43.8,-.8),(5.4,46.4,-1),(7.2,48.8,-1.2),(8.2,51.4,-1.2),(7.6,54,-1),(6.2,55.6,-.8)]
        for i in range(5):
            tip = i >= 3; BM(f'horn_{sd}', ('glow_' if tip else '')+f'horn_{sd}_{i}', (pts[i][0]*sg,)+pts[i][1:], (pts[i+1][0]*sg,)+pts[i+1][1:], 3.8-i*.62, 'tip' if tip else 'horn')
        if L3:
            for i,(x,h) in enumerate(((2.2,3.4),(4.6,2.6))): BM('head',f'crown_spike_{sd}_{i}',(sg*x,45,-.8),(sg*(x+.5),45+h+1.4,-.8),1.6,'trim')
    if L3:
        B('head','helm_top',-5.4,5.4,44.4,46,-6,4.8,'armor'); B('head','helm_back',-5.2,5.2,36,44.4,4.2,5.4,'armor'); B('head','helm_trim',-5.5,5.5,45.8,46.6,-6.1,4.9,'trim')
        for i,(x,h) in enumerate(((-2.2,3),(0,4.6),(2.2,3))): B('head',f'crest_{i}',x-.7,x+.7,46.4,46.4+h,-1.8,.2,'armor2')
    m.group('jaw', [0,37.2,-2.4], 'head')
    B('jaw','jaw_main',-4.3,4.3,33.6,37.4,-6.6,-.4,'skin2'); B('jaw','chin_block',-3,3,33,34.2,-7.2,-5.4,'armor' if L3 else 'skin2')
    for sg in (-1,1): BM('jaw',f'tusk_{sg}',(sg*3,36.8,-6),(sg*3.3,41,-6.3),1.5,'fang')
    for i,x in enumerate((-2,-.65,.65,2)): B('jaw',f'tooth_{i}',x-.4,x+.4,37.2,38.5,-6.5,-6.1,'fang')
    sc = m.T((0,35,-.5))                         # cabeça 20% maior (como na referência: cabeça grande)
    def grow(g, top=True, k=1.2):
        if not top: g['origin'] = [round(sc[i]+(g['origin'][i]-sc[i])*k,3) for i in range(3)]
        for ch in g['children']:
            if isinstance(ch, str):
                e = next(x for x in m.el if x['uuid'] == ch)
                for key in ('from','to','origin'): e[key] = [round(sc[i]+(e[key][i]-sc[i])*k,3) for i in range(3)]
            else: grow(ch, False, k)
    grow(m.G['head'])
    # ================= BRAÇOS E MÃOS =================
    fx = 1.35 if L3 else 1.0
    for sg, sd in ((-1,'right'),(1,'left')):
        X = lambda a, b, sg=sg: mir(sg, a, b); a = f'{sd}_arm'; f = f'{sd}_forearm'
        m.group(a, [sg*8.6,31.6,0], 'body'); m.group(f, [sg*8.8,22,0], a)
        B(a,f'pauldron_{sd}',*X(6.2,12.4),29.8,35.4,-4.8,4.6,'armor'); B(a,f'pauldron_trim_lo_{sd}',*X(6,12.6),29,30,-5,4.8,'trim'); B(a,f'pauldron_trim_hi_{sd}',*X(6,12.6),35.2,36.1,-5,4.8,'trim')
        B(a,f'glow_lava_{sd}',*X(12.4,13),30.8,34,-2.2,2.2,'tip')
        if L3:
            B(a,f'pauldron2_{sd}',*X(7.6,13.4),35.6,39.6,-3.8,3.6,'armor'); B(a,f'pauldron2_trim_{sd}',*X(7.4,13.6),39.4,40.2,-4,3.8,'trim')
            for i,z in enumerate((-2.4,0,2.4)): BM(a,f'pauldron_spike_{sd}_{i}',(sg*10.4,40,z),(sg*(11.6+i*.5),46.4+(i%2),z),2.2,'armor2')
        else:
            BM(a,f'pauldron_spike_{sd}',(sg*9.6,36,0),(sg*10.2,40.8,0),2.4,'armor2'); B(a,f'spike_ring_{sd}',*X(8.8,11.2),36,37.2,-1.4,1.4,'trim')
        B(a,f'upper_{sd}',*X(6.6,11),22.4,30,-2.8,2.8,sk,art=None); B(a,f'biceps_{sd}',*X(6.8,11.2),25.4,29,-3.8,-2.7,sk)
        B(f,f'forearm_{sd}',*X(6.8,11.2),12.4,22.6,-3,3,'skin2')
        B(f,f'bracer_{sd}',*X(6.5,11.5),15.8,20.4,-3.6,3.6,'armor'); B(f,f'bracer_trim_hi_{sd}',*X(6.3,11.7),20.2,21,-3.8,3.8,'trim'); B(f,f'bracer_trim_lo_{sd}',*X(6.3,11.7),15,15.9,-3.8,3.8,'trim')
        for i,z in enumerate((-1.8,1.8)):
            for j,y in enumerate((16.4,18.6)): B(f,f'bracer_stud_{sd}_{i}{j}',*X(11.4,12.9),y,y+1.3,z-.65,z+.65,'armor2')
        BM(f,f'elbow_spike_{sd}',(sg*9,21,3),(sg*9,22,6.4),1.8,'armor2')
        cx, cy, cz = sg*8.9, 10, -1
        def fb(name, x0, x1, y0, y1, z0, z1, mat, a_=None):
            p = (cx+(x0*sg-cx)*fx, cy+(y0-cy)*fx, cz+(z0-cz)*fx); q = (cx+(x1*sg-cx)*fx, cy+(y1-cy)*fx, cz+(z1-cz)*fx)
            B(f, name, min(p[0],q[0]), max(p[0],q[0]), min(p[1],q[1]), max(p[1],q[1]), min(p[2],q[2]), max(p[2],q[2]), mat)
        fb(f'palm_{sd}', 6.8, 11.2, 8.6, 12.8, -3, 3, 'skin2')
        for i in range(4):
            x = 6.9+i*1.08
            fb(f'finger_a_{sd}_{i}', x, x+1, 10.4, 12.6, -5.6, -3, 'skin2'); fb(f'finger_b_{sd}_{i}', x, x+1, 8.2, 10.6, -5.6, -4.4, 'skin2')
            fb(f'knuckle_{sd}_{i}', x+.05, x+.95, 12.4, 13.4, -5.2, -3.8, 'armor2'); fb(f'claw_{sd}_{i}', x+.1, x+.9, 7.2, 8.4, -5.4, -4.5, 'claw')
        fb(f'thumb_{sd}', 6, 6.9, 9, 11.8, -3.4, -.8, 'skin2'); fb(f'thumb_claw_{sd}', 6.1, 6.8, 8, 9.2, -4.2, -3.2, 'claw')
        fb(f'glow_rune_{sd}', 6.9, 11.2, 11.4, 11.9, -5.75, -5.6, 'tip'); fb(f'glow_back_hand_{sd}', 7.8, 10.4, 9.6, 12, 3.1, 3.4, 'tip')
        for i,(w,y0,y1,mt) in enumerate(((1.4,0,2.6,'tip'),(.9,2.2,4.2,'tip'),(.5,3.8,5.4,'trim'))): fb(f'glow_fist_flame_{sd}_{i}', 9-w, 9+w, 13.4+y0, 13.4+y1, -.4-w, -.4+w, mt)
    # ===== ASAS GRANDES (osso + membrana recortada) =====
    for sg, sd in ((-1,'right'),(1,'left')):
        w = f'{sd}_wing'; t = w+'_tip'; el = (sg*19,45,6.4)
        m.group(w, [sg*5,32,5], 'body'); m.group(t, list(el), w)
        B(w,f'{w}_root',*mir(sg,3,7.4),29,35,3.4,7,'wbone')
        BM(w,f'{w}_arm',(sg*5,33,5.2),el,2.6,'wbone'); B(t,f'{w}_knuckle',*mir(sg,17.4,20.6),43.4,46.6,4.8,8,'wbone')
        BM(t,f'{w}_thumb',el,(sg*20,50,6.4),1.2,'claw')
        ends = ((37,41),(38.6,29),(31,17.4),(20,13.4))
        for i,(ex,ey) in enumerate(ends): BM(t,f'{w}_finger_{i}',el,(sg*ex,ey,6),1.5-i*.12,'wbone')
        BM(w,f'{w}_rib_in',(sg*5,31,5.6),(sg*17,22,5.8),1.1,'wbone')
        tips = [(5,28),(14,19),(22,14),(31,17),(38,29),(37.6,41)]
        def bottom(x):
            for (xa,ya),(xb,yb) in zip(tips,tips[1:]):
                if xa <= x <= xb:
                    u = (x-xa)/(xb-xa); return ya+(yb-ya)*u + 3.2*math.sin(u*math.pi)   # vale entre as pontas
            return 28
        def top(x): return 33+(45-33)*(x-5)/14 if x < 19 else 45+(41-45)*(x-19)/19
        for x in range(5, 38):
            lo, hi = bottom(x+.5), top(x+.5)-1.2
            if hi - lo < 1: continue
            B(w if x < 19 else t,f'{w}_web_{x}',*mir(sg,x,x+1),lo,hi,5.5,6.2,'wing')
    # ===== CAUDA GROSSA COM ESPINHOS =====
    pts = [(0,16,4.4),(0,12.4,10.6),(0,8.4,16.6),(0,6.8,22.6),(0,9.6,30)]
    prev = 'body'
    for i,n in enumerate('abcd'):
        g = f'imp_tail_{n}'; m.group(g, list(pts[i]), prev); prev = g
        BM(g,g+'_seg',pts[i],pts[i+1],4.6-i*.9,'skin2' if (i%2 or L3) else 'skin')
        if i < 3: BM(g,g+'_spike',(0,pts[i][1]+2.4,pts[i][2]+3),(0,pts[i][1]+6,pts[i][2]+5),1.4,'armor2')
    for i,(h,z) in enumerate(((5.6,30),(4.2,31.4),(2.6,32.8),(1,34.2))): B(prev,f'tail_blade_{i}',-.5,.5,9.6-h,9.6+h,z,z+1.5,'armor2' if L3 else 'tip')
    return m

def save(m, name):
    buf = io.BytesIO(); m.tex.save(buf, 'PNG'); m.tex.save(D/f'{name}.png')
    base = json.load(open(D/'unholy_summon.bbmodel')); old = {}
    def idx(n):
        if isinstance(n, dict):
            old[n['uuid']] = n['name']
            for c in n['children']: idx(c)
    for n in base['outliner']: idx(n)
    mult = {2: 2.0, 3: 2.6}[m.lv]
    anims = json.loads(json.dumps(base['animations']))
    for an in anims:
        new = {}
        for k, v in an['animators'].items():
            nm = v.get('name') or old.get(k)
            if nm not in m.G: continue
            for kf in v['keyframes']:
                if kf['channel'] == 'position': kf['data_points'] = [{c: float(p[c])*mult for c in 'xyz'} for p in kf['data_points']]
            new[m.G[nm]['uuid']] = v
        an['animators'] = new
    json.dump(dict(meta=base['meta'], name=name, resolution=dict(width=SZ, height=SZ), elements=m.el, outliner=m.root, animations=anims,
        textures=[dict(name=name+'.png', id='0', uuid=U(), uv_width=SZ, uv_height=SZ, source='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode())]),
        open(D/f'{name}.bbmodel','w'), separators=(',',':'))
    print(name, len(m.el), 'cubos')

for lv in (2, 3): save(build(lv), f'unholy_summon_{lv}')
