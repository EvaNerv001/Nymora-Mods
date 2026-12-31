"""Shadow Imp Nivel 2 (Espreitador do Vazio) e Nivel 3 (Arquidemonio). Mesmos ossos/pivos/animacoes do unholy_summon_shadow (nivel 1),
mas geometria, armadura, asas, chifres, caudas e armas PROPRIAS, mais animacoes 'slash' (corte da foice) e 'spit' (cuspe azul).
Pecas 'glow_*' brilham no jogo. Pivos extras: scythe_r/scythe_l (nas forearms), crown_flame, aura."""
import math, json, uuid, random, io, base64, pathlib
from PIL import Image, ImageDraw
D = pathlib.Path(__file__).resolve().parent.parent
src = json.load(open(D/'unholy_summon_shadow.bbmodel'))
SIZE, K = 1024, 2
BASE = dict(skin=(86,60,116), dark=(46,34,68), wine=(156,44,88), web=(88,48,128), bone=(176,156,190), horn=(92,66,122), tip=(48,32,62), mouth=(10,4,14),
  armor=(70,58,102), plate=(124,104,168), trim=(200,162,240), violet=(160,80,245), vhi=(236,190,255), eye2=(255,206,50), eye3=(222,140,255),
  skull=(236,230,244), f1=(120,40,215), f2=(186,96,255), f3=(240,212,255), cloth=(74,40,112), clothb=(130,44,116),
  shaft=(70,66,82), shaftd=(38,34,50), outl=(18,8,32))

def build(level):
    random.seed(40+level); U = lambda: str(uuid.UUID(int=random.getrandbits(128)))
    L3 = level == 3; MAT = dict(BASE)
    tex = Image.new('RGBA', (SIZE,SIZE)); d = ImageDraw.Draw(tex); shelf = [0,0,0]
    def alloc(w,h):
        x,y,hh = shelf
        if x+w+1 > SIZE: x,y,hh = 0,y+hh+1,0
        assert y+h <= SIZE, 'textura cheia'
        shelf[:] = [x+w+1,y,max(hh,h)]; return x,y
    def paint(mat,w,h,light):
        x0,y0 = alloc(w,h); glow = mat in ('violet','vhi','f1','f2','f3','eye2','eye3')
        for y in range(0,h,2):
            for x in range(0,w,2):
                c = MAT[mat]; v = light*random.choice((.85,.93,1,1,1.08,1.16))
                if glow: v = random.choice((.9,1,1,1.1,1.2))
                if mat in ('skin','armor') and random.random() < .1: c = MAT['wine']
                if mat == 'plate' and (x//2+y//2) % 5 == 0: c = MAT['trim']
                if mat == 'horn' and (y//2)%3 == 0: v *= .66
                d.rectangle((x0+x,y0+y,x0+min(w,x+2)-1,y0+min(h,y+2)-1), fill=tuple(min(255,int(q*v)) for q in c)+(255,))
        return [x0,y0,x0+w,y0+h]
    groups, elements, root = {}, [], []
    def group(name,pivot,parent=None):
        g = dict(name=name,uuid=U(),origin=pivot,rotation=[0,0,0],children=[],isOpen=False)
        (groups[parent]['children'] if parent else root).append(g); groups[name] = g
    GL = ('violet','vhi','f1','f2','f3','eye2','eye3')
    def box(g,name,x0,x1,y0,y1,z0,z1,mat,rot=None,piv=None):
        if mat in GL and not name.startswith('glow'): name = 'glow_'+name
        w,h,z = (max(2,round(v*K)) for v in (x1-x0,y1-y0,z1-z0))
        f = dict(north=paint(mat,w,h,1),south=paint(mat,w,h,.85),east=paint(mat,z,h,.92),west=paint(mat,z,h,.92),up=paint(mat,w,z,1.25),down=paint(mat,w,z,.65))
        e = dict(name=name,uuid=U(),type='cube',box_uv=False,origin=piv or [(x0+x1)/2,(y0+y1)/2,(z0+z1)/2],rotation=rot or [0,0,0],
                 faces={k:{'uv':v,'texture':0} for k,v in f.items()})
        e['from'],e['to'] = [x0,y0,z0],[x1,y1,z1]; elements.append(e); groups[g]['children'].append(e['uuid'])
    def beam(g,name,p,q,w,mat,dz=None):
        v = [q[i]-p[i] for i in range(3)]; Ln = math.sqrt(sum(a*a for a in v)) or .01; c = [(p[i]+q[i])/2 for i in range(3)]; dz = dz or w
        rot = [math.degrees(math.asin(max(-1,min(1,v[2]/Ln)))), 0, math.degrees(math.atan2(-v[0],v[1]))]
        box(g,name,c[0]-w/2,c[0]+w/2,c[1]-Ln/2-.2,c[1]+Ln/2+.2,c[2]-dz/2,c[2]+dz/2,mat,rot,c)
    mx = lambda s,a,b: (min(a*s,b*s),max(a*s,b*s)); P = lambda s,x,y,z: (x*s,y,z)
    SIDES = (('right',-1),('left',1)); skin = 'bone' if False else 'skin'
    hm = 'skull' if L3 else 'skin'
    group('imp',[0,0,0]); group('body',[0,15,1],'imp')
    # ---------- tronco: costelas e coluna expostas, placa de armadura
    cw = 3.1 if L3 else 2.8
    box('body','pelvis',-3,3,13.8,16.4,-.6,2.9,'armor'); box('body','waist',-1.8,1.8,16,19.4,-.2,2.3,'dark')
    box('body','chest_core',-cw,cw,19,25.2,-1,2.7,'dark'); box('body','shoulders',-4.2,4.2,23.6,25.8,-.8,2.5,'armor')
    for i,(y,w) in enumerate(((19.4,2.9),(20.8,3.3),(22.2,3.6))):
        for sd,s in SIDES: box('body',f'rib_{sd}_{i}',*mx(s,.5,w+(.4 if L3 else 0)),y,y+.8,-1.8,.4,'bone')
    box('body','sternum',-.4,.4,19.2,24,-2,-1,'bone')
    for i in range(8): box('body',f'vertebra_{i}',-.6,.6,15.4+i*1.25,16.2+i*1.25,2.5,3.6,'bone')
    box('body','neck',-1.2,1.2,25,28,-1.5,.9,'dark')
    box('body','glow_core',-.8,.8,21,22.6,-2.4,-1.9,'violet')       # nucleo de energia violeta
    box('body','belt',-3.1,3.1,15.6,16.6,-.8,3,'plate'); box('body','buckle',-.9,.9,15.5,16.7,-1.3,-.8,'trim'); box('body','glow_buckle',-.4,.4,15.8,16.4,-1.4,-1.3,'violet')
    # peitoral em placas: nivel 2 = cinta + ombreiras; nivel 3 = peitoral completo com espinhos
    box('body','chest_plate',-cw-.4,cw+.4,22.4,25.4,-2.2,-.9,'plate'); box('body','plate_trim',-cw-.5,cw+.5,22.2,22.7,-2.3,-.8,'trim')
    for sd,s in SIDES:
        a = 4.2 if not L3 else 5.2
        box('body',f'pauldron_{sd}',*mx(s,3.4,a+2.2),24.6,26.8,-1.6,2.6,'plate'); box('body',f'pauldron_rim_{sd}',*mx(s,3.3,a+2.4),24.3,24.9,-1.8,2.8,'trim')
        for i in range(3 if L3 else 2):
            beam('body',f'pauldron_spike_{sd}_{i}',P(s,a+.4+i*.9,26.6,-.2+i*1.1),P(s,a+1.4+i*1.2,29.2+i*1.3,.2+i*1.1),1.1-i*.2,'horn')
        box('body',f'glow_pauldron_gem_{sd}',*mx(s,a+.6,a+1.4),25.2,26,-1.9,-1.6,'violet')
    if L3:
        for i,y in enumerate((17.6,19.4,21.2)): box('body',f'abs_plate_{i}',-1.5,1.5,y,y+1.2,-1.5,-.6,'plate')
        box('body','gorget',-3,3,25.6,27,-1.9,1.2,'plate'); box('body','gorget_trim',-3.1,3.1,26.8,27.3,-2,1.3,'trim')
    else:
        box('body','scarf',-2.4,2.4,25,27.4,-2.2,1.4,'wine'); box('body','scarf_knot',-1,1,23.6,25.2,-2.7,-1.9,'wine')
        for i,(x,l) in enumerate(((-.9,4.4),(.9,3.2))): box('body',f'scarf_tail_{i}',x-.6,x+.6,23.6-l,23.7,-3,-2.3,'wine',[0,0,6*(i*2-1)])
    # taparrabo rasgado
    for i,x in enumerate((-2.4,-.8,.8,2.4)): box('body',f'loin_{i}',x-.7,x+.7,10.6-(i%2)*1.2,15.8,-1.1,-.4,'cloth')
    # ---------- cabeca
    group('head',[0,26.5,0],'body')
    box('head','skull',-3.5,3.5,28,33.8,-4.1,1.9,hm); box('head','skull_top',-2.7,2.7,33.6,34.6,-3.3,1.1,'dark')
    box('head','muzzle',-2.3,2.3,27.4,29.8,-4.9,-2,hm); box('head','nose',-.8,.8,29.4,30.8,-5.3,-4.1,'bone')
    box('head','mouth',-1.8,1.8,28.3,28.7,-5.05,-4.8,'mouth')
    ec = 'eye3' if L3 else 'eye2'
    for sd,s in SIDES:
        if L3: box('head',f'socket_{sd}',*mx(s,.6,3),30.4,32,-4.3,-4,'mouth',[0,0,10*s])
        box('head',f'glow_eye_{sd}',*mx(s,.8,2.8),30.7,31.8,-4.4,-4.05,ec,[0,0,13*s])
        box('head',f'brow_{sd}',*mx(s,.4,3.6),31.8,32.9,-4.8,-3.7,'plate' if L3 else 'dark',[0,0,22*s])
        box('head',f'cheekbone_{sd}',*mx(s,2.2,3.8),29,30.2,-4.4,-2,'bone',[0,0,14*s])
        for i,(x0,x1,y0,y1) in enumerate(((3.2,5.2,29.6,32.4),(5,6.8,30.8,33.4),(6.6,8.2,32,34.4),(7.8,9.2,33.4,35.4))):
            box('head',f'ear_{sd}_{i}',*mx(s,x0,x1),y0,y1,-1,-.2,'skin' if i%2 == 0 else 'wine')
        box('head',f'glow_ear_ring_{sd}',*mx(s,4.2,4.8),30.4,31,-1.2,-.9,'violet')
    for i,x in enumerate((-1.4,-.5,.5,1.1)): box('head',f'fang_{i}',x,x+.4,27.9,28.7,-5.1,-4.8,'bone')
    group('jaw',[0,28,-1.5],'head'); box('jaw','jaw_main',-1.9,1.9,26.6,27.6,-4.6,-1,'dark'); box('jaw','chin',-.8,.8,25.8,26.8,-4.5,-3.2,'dark')
    if L3:
        for i in range(4): box('jaw',f'tooth_{i}',-1.6+i*.9,-1.1+i*.9,27.6,28.3,-4.5,-4.2,'bone')
    # chifres grandes, curvos, pontas de energia violeta
    for sd,s in SIDES:
        g = f'horn_{sd}'; group(g,[2*s,33.5,-1],'head')
        pts = ([(1.8,33.4,-1.4),(3,35.6,-1.8),(3.9,38.4,-1.4),(5.2,40.8,-.2),(7,42.4,1.3),(9,42.9,2.8),(10.8,42.4,4)] if not L3 else
               [(1.8,33.4,-1.4),(3.4,36,-1.9),(4.6,39.4,-1.5),(5.8,43,-.4),(7.8,46,1.3),(10.4,47.6,3.2),(13,47.6,5)])
        n = len(pts)-1
        for i in range(n): beam(g,f'{g}_{i}',P(s,*pts[i]),P(s,*pts[i+1]),(3.0 if L3 else 2.5)-i*(.4 if L3 else .34),'horn' if i < n-2 else 'violet')
        for i in range(1,n-2): box(g,f'glow_horn_vein_{i}',*mx(s,pts[i][0]-.2,pts[i][0]+.2),pts[i][1]-.5,pts[i][1]+.5,pts[i][2]-1.55,pts[i][2]-1.3,'violet')
        if L3:  # chifre inferior varrido para tras
            h2 = f'horn_low_{sd}'; group(h2,[3.2*s,31,.5],'head')
            q = [(3.4,31.4,.4),(5.6,31.6,2),(7.6,30.8,3.8),(9,29.4,5.4)]
            for i in range(3): beam(h2,f'{h2}_{i}',P(s,*q[i]),P(s,*q[i+1]),1.8-i*.5,'horn' if i < 2 else 'violet')
    # coroa (nivel 3): aro osseo + espinhos + chamas violetas
    if L3:
        box('head','crown_band',-4.2,4.2,33.4,34.6,-4.2,2.2,'bone')
        for i,(x,h) in enumerate(((-3.8,3.4),(-1.9,2.4),(-.5,5),(1,2.4),(2.8,3.4))):
            box('head',f'crown_spike_{i}',x,x+1.1,34.6,34.6+h,-4,-2.9,'bone'); box('head',f'crown_spike_b_{i}',x,x+1.1,34.6,34.6+h*.8,.6,1.7,'bone')
        box('head','glow_crown_gem',-.7,.7,33.5,34.5,-4.45,-4.2,'violet')
        group('crown_flame',[0,38,-1.5],'head')
        for i,(x,z,k) in enumerate(((0,-3.5,1.5),(-3.2,-3.5,1),(3.2,-3.5,1),(-3.2,.5,1),(3.2,.5,1),(0,.5,1.1))):
            gname = f'crown_flame_{i}'; group(gname,[x,39.2,z],'crown_flame')
            for j,(w,y0,y1,m) in enumerate(((.9,0,2.6,'f1'),(.6,1.4,4.0,'f2'),(.3,2.4,4.6,'f3'))):
                box(gname,f'glow_cf{i}_{j}',x-w*k,x+w*k,39.2+y0*k,39.2+y1*k,z-w*k,z+w*k,m)
        # mascara de ossos (nivel 3): placas de osso na testa e maxilar com espinhos
        box('head','bone_mask',-2.4,2.4,32.4,33.4,-4.6,-3.8,'bone')
    # ---------- bracos longos com bracadeiras, e as FOICES (osso proprio dentro do antebraco)
    for sd,s in SIDES:
        a = f'{sd}_arm'; f = f'{sd}_forearm'
        group(a,[4.2*s,24.6,.6],'body'); group(f,[6*s,18,1.4],a)
        box(a,f'{sd}_shoulder',*mx(s,3.2,5.4),23.2,25.6,-.6,1.8,'skin')
        beam(a,f'{sd}_upper',P(s,4.4,24,.6),P(s,6,18,1.4),1.6,'skin')
        box(f,f'{sd}_elbow',*mx(s,5.1,7),17.2,18.8,.6,2.4,'bone'); box(f,f'{sd}_elbow_spike',*mx(s,6.4,8.4),17.6,18.4,1,1.8,'plate')
        beam(f,f'{sd}_lower',P(s,6,18,1.4),P(s,6.8,11.4,-.8),1.5,'skin')
        box(f,f'{sd}_bracer',*mx(s,5.6,7.8),12.6,15.6,-1.8,.4,'plate'); box(f,f'{sd}_bracer_trim',*mx(s,5.5,7.9),15.2,15.8,-1.9,.5,'trim'); box(f,f'glow_bracer_{sd}',*mx(s,6.2,7.2),13.6,14.6,-1.95,-1.8,'violet')
        hold = (not L3) or s < 0
        box(f,f'{sd}_hand',*mx(s,5.9,7.9),9.6,11.6,-1.9,-.1,'dark')
        if hold:   # punho fechado em volta do cabo: palma, 3 dedos na frente, ponta dos dedos atras do cabo, polegar por cima
            box(f,f'{sd}_palm',*mx(s,5.6,8.2),9.0,12.4,-2.0,.2,'skin')
            for i in range(3):
                y0 = 9.2+i*1.05
                box(f,f'{sd}_finger_{i}',*mx(s,5.7,8.1),y0,y0+.9,-2.7,-1.9,'skin'); box(f,f'{sd}_knuckle_{i}',*mx(s,5.8,8.0),y0+.15,y0+.75,-2.85,-2.7,'bone')
                box(f,f'{sd}_fingertip_{i}',*mx(s,5.8,8.0),y0,y0+.8,.1,.7,'skin'); box(f,f'{sd}_claw_{i}',*mx(s,6.2,7.6),y0+.1,y0+.6,.7,1.1,'tip')
            box(f,f'{sd}_thumb_w',*mx(s,5.5,7.2),12.2,13.1,-2.3,-.5,'skin'); box(f,f'{sd}_wristguard',*mx(s,5.5,8.3),12.4,13.6,-2.3,.5,'plate')
        else:
            for i,x in enumerate((6,6.8,7.6)):
                beam(f,f'{sd}_finger_{i}',P(s,x,9.8,-1),P(s,x+.2*(i-1),7.8,-1.7),.6,'skin'); beam(f,f'{sd}_claw_{i}',P(s,x+.2*(i-1),7.8,-1.7),P(s,x+.25*(i-1),6.5,-2.5),.4,'tip')
            beam(f,f'{sd}_thumb',P(s,6,11,-1.2),P(s,5,9.4,-2.2),.6,'skin')
        X = 6.9*s
        if not L3:   # ===== ADAGA DO VAZIO (14 cubos): lamina 10x2x1, guarda 4x1x1, empunhadura 3 + pomo. Pegada invertida, lamina para frente/baixo
            sg = f'dagger_{sd[0]}'; group(sg,[X,10.6,-1],f); groups[sg]['rotation'] = [34,0,0]
            c = 6.9
            box(sg,f'{sg}_pommel',*mx(s,c-.9,c+.9),12.4,13.4,-1.9,-.1,'trim'); box(sg,f'{sg}_pommel_gem',*mx(s,c-.4,c+.4),12.6,13.2,-2,-1.9,'violet')
            box(sg,f'{sg}_grip',*mx(s,c-.6,c+.6),9.4,12.4,-1.6,-.4,'shaftd')                      # empunhadura = 3 cubos (atravessa o punho)
            for k in range(3): box(sg,f'{sg}_wrap_{k}',*mx(s,c-.72,c+.72),9.6+k*1.0,10.0+k*1.0,-1.72,-.28,'wine')
            box(sg,f'{sg}_guard',*mx(s,c-2,c+2),8.4,9.4,-1.5,-.5,'plate')                          # guarda 4x1x1
            box(sg,f'{sg}_guard_trim',*mx(s,c-2.1,c+2.1),9.0,9.5,-1.6,-.4,'trim'); box(sg,f'{sg}_guard_gem',*mx(s,c-.5,c+.5),8.5,9.3,-1.6,-1.5,'violet')
            for e_ in (-1,1): box(sg,f'{sg}_guard_tip_{e_}',*mx(s,c+e_*2,c+e_*2.6),8.0,9.0,-1.5,-.5,'outl')
            # lamina 10x2x1: 10 degraus de 1, contorno escuro dos lados + miolo em gradiente violeta -> lilas (brilha no jogo)
            gradm = ('f1','f1','f1','f2','f2','f2','f2','f3','f3','f3')
            for k in range(10):
                y1 = 8.4-k; y0 = y1-1; hw = 1.0 if k < 8 else (.6 if k == 8 else .3)      # ponta afinando nos 2 ultimos
                box(sg,f'{sg}_blade_out_l_{k}',*mx(s,c-hw,c-hw+.3),y0,y1,-1.55,-.45,'outl'); box(sg,f'{sg}_blade_out_r_{k}',*mx(s,c+hw-.3,c+hw),y0,y1,-1.55,-.45,'outl')
                box(sg,f'{sg}_blade_{k}',*mx(s,c-hw+.3,c+hw-.3),y0,y1,-1.5,-.5,gradm[k])
                box(sg,f'{sg}_blade_edge_{k}',*mx(s,c+hw-.45,c+hw-.3),y0,y1,-1.52,-.48,'vhi')   # fio brilhante
            box(sg,f'{sg}_blade_back',*mx(s,c-.55,c+.55),-1.6,-1.0,-1.5,-.5,'outl')
            for k,(y,xo,m) in enumerate(((6.8,1.5,'f2'),(4.6,-1.5,'f3'),(2.6,1.4,'f2'),(.4,-1.2,'f3'),(-2.2,0,'f3'))):
                box(sg,f'{sg}_wisp_{k}',*mx(s,c+xo-.3,c+xo+.3),y-.35,y+.35,-1.3+(k%2)*.5,-.7+(k%2)*.5,m)   # energia do vazio ao redor do fio
        elif s < 0:  # ===== FOICE DO CEIFADOR (42 cubos): cabo 36 + encaixe 4x4x3 + lamina curva 16x6x2 (grupo proprio, virada para fora/frente)
            sg = 'scythe_r'; group(sg,[X,10.6,-1],f); groups[sg]['rotation'] = [-10,0,0]
            cx = -6.9; SH0 = -1.0; T = 35.0                                                   # cabo de y=-1 a y=35 (36 cubos); encaixe 35..39; ponteira -3
            box(sg,'scythe_shaft',cx-.6,cx+.6,SH0,T,-1.6,-.4,'shaft')
            box(sg,'scythe_grip',cx-.75,cx+.75,8.2,13.8,-1.75,-.25,'shaftd')
            for k in range(6): box(sg,f'scythe_wrap_{k}',cx-.85,cx+.85,8.4+k*.9,8.8+k*.9,-1.85,-.15,'wine')
            for k,y in enumerate((3,17,22,27,31.5)): box(sg,f'scythe_ring_{k}',cx-.85,cx+.85,y,y+.8,-1.85,-.15,'shaftd'); box(sg,f'scythe_ring_trim_{k}',cx-.9,cx+.9,y+.8,y+1.1,-1.9,-.1,'trim')
            for k,y in enumerate((5.5,18.8,24,28.8)): box(sg,f'scythe_rune_{k}',cx-.3,cx+.3,y,y+1.3,-1.68,-1.6,'violet')
            box(sg,'scythe_ferrule',cx-1,cx+1,-3,SH0,-2,0,'plate'); box(sg,'scythe_ferrule_gem',cx-.4,cx+.4,-2.6,-1.4,-2.1,-2,'violet')
            box(sg,'scythe_head',cx-2,cx+2,T,T+4,-2.5,.5,'plate')                              # encaixe 4x4x3
            box(sg,'scythe_head_trim_lo',cx-2.15,cx+2.15,T,T+.6,-2.65,.65,'trim'); box(sg,'scythe_head_trim_hi',cx-2.15,cx+2.15,T+3.4,T+4,-2.65,.65,'trim')
            box(sg,'scythe_head_core',cx-1,cx+1,T+1,T+3,-2.62,-2.5,'violet'); box(sg,'scythe_head_dark',cx-1.3,cx+1.3,T+.7,T+3.3,-2.55,-2.5,'outl')
            for e_ in (-1,1): beam(sg,f'scythe_head_horn_{e_}',(cx+e_*1.6,T+4,-1),(cx+e_*2.3,T+6.2,-1),1.0,'shaftd')
            # lamina: arco no plano y-z, depois o grupo gira 50 graus em torno do cabo (aparece de frente e de lado)
            bg = 'scythe_blade_g'; group(bg,[cx,T+2,-1],sg); groups[bg]['rotation'] = [0,50,0]
            R_ = 18.5; N = 10; PH = math.radians(60); yc,zc = T+3.2-R_, -1.5
            path = [(yc+R_*math.cos(PH*q/N), zc-R_*math.sin(PH*q/N), PH*q/N) for q in range(N+1)]
            wdt = lambda q: 6.0*(1-q/N)**.85+.7
            cen = [(py-math.cos(ph)*wdt(q)/2, pz+math.sin(ph)*wdt(q)/2) for q,(py,pz,ph) in enumerate(path)]
            gradb = ('f1','f1','f1','f2','f2','f2','f3','f3','f3','f3')
            for q in range(N):
                (y0,z0),(y1,z1) = cen[q],cen[q+1]; wd = (wdt(q)+wdt(q+1))/2
                beam(bg,f'scythe_blade_out_{q}',(cx,y0,z0),(cx,y1,z1),1.0,'outl',dz=wd+.8)          # contorno escuro (so aparece na borda)
                beam(bg,f'scythe_blade_{q}',(cx,y0,z0),(cx,y1,z1),2.0,gradb[q],dz=wd)              # miolo brilhante com gradiente
                ey0,ez0 = y0-math.cos(path[q][2])*wd/2, z0+math.sin(path[q][2])*wd/2; ey1,ez1 = y1-math.cos(path[q+1][2])*wd/2, z1+math.sin(path[q+1][2])*wd/2
                beam(bg,f'scythe_edge_{q}',(cx,ey0,ez0),(cx,ey1,ez1),2.3,'vhi',dz=.45)               # fio brilhante na borda interna
                if q in (1,3,5): box(bg,f'scythe_blade_rune_{q}',cx+1.0,cx+1.12,(y0+y1)/2-.4,(y0+y1)/2+.4,(z0+z1)/2-.4,(z0+z1)/2+.4,'violet'); box(bg,f'scythe_blade_rune_b{q}',cx-1.12,cx-1.0,(y0+y1)/2-.4,(y0+y1)/2+.4,(z0+z1)/2-.4,(z0+z1)/2+.4,'violet')
            for q in range(1,N,2): beam(bg,f'scythe_spine_{q}',(cx,path[q][0],path[q][1]),(cx,path[q+1][0],path[q+1][1]),2.3,'trim',dz=.5)   # lomba
            tl = cen[-1]
            for k in range(6): box(bg,f'scythe_trail_{k}',cx-.4+(k%2)*.3-.15,cx+.4+(k%2)*.3-.15,tl[0]-1.2-k*1.5,tl[0]-.5-k*1.5,tl[1]-.9+k*.1,tl[1]-.2+k*.1,'f2' if k%2 else 'f3')   # rastro de vazio
        else:   # mao esquerda segura uma chama violeta
            gname = 'hand_flame'; group(gname,[6.9,12.6,-1.4],f)
            for j,(w,y0,y1,m) in enumerate(((1.5,0,3.2,'f1'),(1,.8,4.8,'f2'),(.55,1.6,5.4,'f3'))):
                box(gname,f'glow_hf_{j}',6.9-w,6.9+w,11.6+y0,11.6+y1,-1.5-w,-1.5+w,m)
            for k in range(4): box(gname,f'ember_{k}',6.9-.3+(k-1.5)*.8,6.9+.3+(k-1.5)*.8,17.5+k*1.2,18+k*1.2,-2+(k%2),-1.5+(k%2),'f3')
    # ---------- pernas com grevas
    for sd,s in SIDES:
        g = f'{sd}_leg'; group(g,[1.9*s,15,1],'imp')
        beam(g,f'{sd}_thigh',P(s,1.9,15,1),P(s,2.7,8.8,-1.4),2,'skin'); box(g,f'{sd}_knee',*mx(s,1.6,3.9),7.9,9.7,-2.5,-.6,'plate'); box(g,f'glow_knee_{sd}',*mx(s,2.3,3.1),8.3,9.3,-2.6,-2.5,'violet')
        beam(g,f'{sd}_shin',P(s,2.7,8.8,-1.4),P(s,2.9,2.6,2),1.6,'armor'); beam(g,f'{sd}_ankle',P(s,2.9,2.6,2),P(s,2.9,.8,.4),1.3,'skin')
        box(g,f'{sd}_greave',*mx(s,2,3.9),4.2,7.4,-1.4,.2,'plate')
        box(g,f'{sd}_foot',*mx(s,1.8,4.1),0,1.2,-1.8,1.2,'dark')
        for i,x in enumerate((1.8,2.65,3.5)): box(g,f'{sd}_toe_{i}',*mx(s,x,x+.6),0,.8,-3.4,-1.7,'tip')
    # ---------- asas grandes: membrana interpolada, 4 ou 5 dedos, borda violeta
    f_ = 1.7 if L3 else 1.42; nrib = 5 if L3 else 4; PV = (1.8,23.4,3)
    S = lambda x,y,z: (PV[0]+(x-PV[0])*f_, PV[1]+(y-PV[1])*f_, z)
    cols = ((2,21,23.4),(3,19.6,24.6),(4,21.4,25.8),(5,18.8,26.8),(6,20.6,27.2),(7,19.4,27.8),(8,18,28),(9,20.4,27.8),(10,19.6,27.4),(11,21.8,27),(12,20,26.4),(13,23,25.6),(14,22.4,24.6))
    sc_ = [(PV[0]+(x-PV[0])*f_, PV[1]+(lo-PV[1])*f_*(1.08 if L3 else 1), PV[1]+(hi-PV[1])*f_) for x,lo,hi in cols]
    def interp(x,i):
        for k in range(len(sc_)-1):
            if sc_[k][0] <= x <= sc_[k+1][0]:
                t = (x-sc_[k][0])/(sc_[k+1][0]-sc_[k][0]); return sc_[k][i]*(1-t)+sc_[k+1][i]*t
        return sc_[-1][i]
    tipx = S(8,28.4,4)[0]
    for sd,s in SIDES:
        w = f'{sd}_wing'; t = w+'_tip'; tp = S(8,28.4,4)
        group(w,[1.8*s,23.4,3],'body'); group(t,[tp[0]*s,tp[1],4],w)
        beam(w,f'{w}_arm',P(s,*S(1.8,23,3.2)),P(s,*S(5,27,3.8)),1.5 if L3 else 1.3,'bone'); beam(w,f'{w}_arm2',P(s,*S(5,27,3.8)),P(s,tp[0],tp[1],4),1.2,'bone')
        beam(t,f'{w}_thumb',P(s,tp[0],tp[1],4),P(s,tp[0]+.4,tp[1]+3,3.6),.7,'violet')
        ends = [S(13.8,25,4.2),S(12.4,21,4.2),S(10.2,18.6,4.2),S(7.8,17.4,4.2),S(5.4,18,4.2)][:nrib]
        for i,en in enumerate(ends): beam(t if i < 3 else w,f'{w}_rib_{i}',P(s,tp[0],tp[1],4),P(s,*en),.7,'bone')
        xi = 2.0
        while xi < sc_[-1][0]:
            g_ = w if xi < tipx else t; lo,hi = interp(xi,1),interp(xi,2)
            box(g_,f'{w}_web_{int(xi*10)}',*mx(s,xi,xi+1),lo,hi,4,4.3,'web'); box(g_,f'{w}_rag_{int(xi*10)}',*mx(s,xi+.25,xi+.7),lo-1.4,lo,4,4.3,'web')
            if int(xi) % 2 == 0: box(g_,f'glow_{w}_edge_{int(xi*10)}',*mx(s,xi,xi+1),lo-.3,lo+.3,4.01,4.32,'violet')
            xi += 1
    # ---------- cauda longa, ponta de laminas violeta
    prev = 'body'; pts = [(0,14.6,2.8),(0,11,6.2),(0,7.4,10),(0,4.4,13.4),(0,3.4,18.2)]
    for i,n in enumerate('abcd'):
        g = f'imp_tail_{n}'; group(g,list(pts[i]),prev); prev = g
        beam(g,g+'_seg',pts[i],pts[i+1],1.5-i*.22,'dark'); box(g,f'{g}_ring',-.9+i*.15,.9-i*.15,pts[i][1]-.2,pts[i][1]+.4,pts[i][2]-.9,pts[i][2]+.9,'plate')
    e = [(0,3.4,18.2),(0,3.4,23)]
    beam(prev,'tail_ext',e[0],e[1],.8,'dark')
    for i,(h,z) in enumerate(((3,23),(2.2,24.4),(1.4,25.8),(.6,27))): box(prev,f'glow_tail_blade_{i}',-.35,.35,3.4-h,3.4+h,z,z+1.5,'violet')
    # ---------- DETALHES EXTRAS (mais cubos): espinhos dorsais, tassets, botas, chifres e cauda com espinhos, veios de energia nas asas
    for i in range(6 if L3 else 4): beam('body',f'back_spike_{i}',(0,16.2+i*1.7,3.6),(0,17.6+i*1.7,5.2+(.5 if i%2 else 0)),1.0-i*.06,'horn' if i%2 else 'plate')
    for i in range(6 if L3 else 4): box('body',f'back_gem_{i}',-.3,.3,16.4+i*1.7,17+i*1.7,5.1,5.4,'violet')
    for k,x in enumerate((-2.6,0,2.6)):
        if L3 or k != 1: box('body',f'tasset_{k}',x-1.1,x+1.1,10.4+(k%2)*.8,15.4,-1.4,-.6,'plate'); box('body',f'tasset_trim_{k}',x-1.15,x+1.15,10.3+(k%2)*.8,10.8+(k%2)*.8,-1.5,-.5,'trim')
    for sd,s in SIDES:
        g = f'{sd}_leg'
        box(g,f'{sd}_thigh_plate',*mx(s,1.2,3.4),10.2,13.8,-1.4,.6,'armor'); box(g,f'{sd}_thigh_trim',*mx(s,1.1,3.5),13.4,13.9,-1.5,.7,'trim')
        beam(g,f'{sd}_heel_spike',P(s,2.9,1,1.6),P(s,2.9,3,3.8),1,'horn'); box(g,f'{sd}_boot_cap',*mx(s,1.7,4.2),1.1,2,-1.9,.8,'plate')
        box('head',f'{sd}_cheek_spike_a',*mx(s,3.4,4.6),28.4,29.2,-3.4,-2.4,'bone'); beam('head',f'{sd}_cheek_spike_b',P(s,3.4,29.4,-3),P(s,5.6,28.6,-3.4),.9,'bone')
        h_ = f'horn_{sd}'
        for i,(y,z) in enumerate(((35.4,-1.8),(37.6,-1.7),(39.6,-1.2))): beam(h_,f'{h_}_spur_{i}',P(s,2.9+i*.4,y,z),P(s,1.2+i*.2,y+1.8,z-.8),.8,'bone')
        w_ = f'{sd}_wing'
        for i in range(3): box(w_,f'{w_}_vein_{i}',*mx(s,2.4+i*1.8,3+i*1.8),21+i*1.2,24+i*1.2,4.3,4.5,'violet')
    for i,n in enumerate('abcd'):
        for sd,sx in (('l',-1),('r',1)): beam(f'imp_tail_{n}',f'tail_spike_{n}{sd}',(0,pts[i][1]-.5,pts[i][2]),(sx*1.7,pts[i][1]-.2,pts[i][2]+.8),.7,'bone')
    if L3:
        # tunica/manto cerimonial: tabardo frontal, abas laterais e traseiras (centro livre para a cauda), runas violeta
        for k,(x0,x1,y0) in enumerate(((-2.4,-.8,4.2),(-.8,.8,3),(.8,2.4,4.2))):
            box('body',f'tabard_{k}',x0,x1,y0,16.4,-3.2,-2.4,'cloth'); box('body',f'tabard_hem_{k}',x0,x1,y0-.7,y0+.1,-3.3,-2.3,'clothb')
        for k,y in enumerate((8.4,10.6,12.8)): box('body',f'tabard_rune_{k}',-.35,.35,y,y+1,-3.3,-3.25,'violet')
        for sd,s in SIDES:
            for k,(a_,b_,y0) in enumerate(((3.2,4.4,5.4),(4.4,5.6,6.6))): box('body',f'robe_side_{sd}_{k}',*mx(s,a_,b_),y0,15.6,-1.2,2.8,'cloth'); box('body',f'robe_side_hem_{sd}_{k}',*mx(s,a_,b_),y0-.7,y0+.1,-1.3,2.9,'clothb')
            for k,(a_,b_,y0) in enumerate(((.9,2.6,5),(2.6,4.2,6.4))): box('body',f'robe_back_{sd}_{k}',*mx(s,a_,b_),y0,15.8,3.4,4.2,'cloth'); box('body',f'robe_back_hem_{sd}_{k}',*mx(s,a_,b_),y0-.7,y0+.1,3.3,4.3,'clothb')
            box('body',f'robe_back_rune_{sd}',*mx(s,1.4,2),9,11,4.25,4.3,'violet')
            for k,(dx,k2) in enumerate(((0,1.2),(1.1,.9),(2.1,.7))):   # chamas pequenas nas ombreiras
                gname = f'shoulder_flame_{sd}_{k}'; group(gname,[(5.8+dx)*s,27.5,.8],'body')
                for j,(w,y0,y1,m) in enumerate(((.7,0,2.2,'f1'),(.45,.8,3.2,'f2'),(.25,1.4,3.6,'f3'))): box(gname,f'flame_{sd}_{k}_{j}',(5.8+dx)*s-w*k2,(5.8+dx)*s+w*k2,27.4+y0*k2,27.4+y1*k2,.8-w*k2,.8+w*k2,m)
    # ---------- aura de cacos de energia (nivel 3)
    if L3:
        group('aura',[0,20,0],'imp')
        for i in range(10):
            a_ = i*0.628; r = 9+3*math.sin(i*2.3); y = 8+i*3.1; xx,zz = math.cos(a_)*r, math.sin(a_)*r+1
            box('aura',f'glow_shard_{i}',xx-.5,xx+.5,y-.9,y+.9,zz-.5,zz+.5,'vhi' if i%3==0 else 'violet',[20*i%45,30*i%90,15])
    # ---------- animacoes: herda as do nivel 1 e acrescenta slash / spit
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
    def clip(name,length,spec):
        an = dict(uuid=U(),name=name,length=length,loop='once',animators={})
        for gname,chs in spec.items():
            kfs = []
            for ch,keys in chs.items():
                for tm,x,y,z in keys: kfs.append(dict(channel=ch,uuid=U(),time=tm,interpolation='catmullrom',data_points=[dict(x=x,y=y,z=z)]))
            an['animators'][groups[gname]['uuid']] = dict(name=gname,type='bone',keyframes=kfs)
        anims.append(an)
    R = lambda *k: {'rotation':list(k)}
    clip('slash',1.0,{ 'body':R((0,0,0,0),(.35,-8,-22,0),(.55,14,30,0),(1,0,0,0)),
        'right_arm':R((0,0,0,0),(.35,-70,0,-20),(.55,95,0,10),(1,0,0,0)), 'left_arm':R((0,0,0,0),(.35,-40,0,20),(.6,80,0,-10),(1,0,0,0)),
        'right_wing':R((0,0,0,0),(.35,0,-14,0),(.6,0,12,0),(1,0,0,0)),'left_wing':R((0,0,0,0),(.35,0,14,0),(.6,0,-12,0),(1,0,0,0)),
        'head':R((0,0,0,0),(.35,8,-10,0),(.55,-10,12,0),(1,0,0,0))})
    clip('spit',1.6,{ 'body':R((0,0,0,0),(.7,16,0,0),(.8,16,0,0),(.95,-16,0,0),(1.6,0,0,0)),
        'head':R((0,0,0,0),(.7,26,0,0),(.8,26,0,0),(.95,-20,0,0),(1.6,0,0,0)),
        'jaw':R((0,0,0,0),(.55,-12,0,0),(.8,-44,0,0),(1.0,-54,0,0),(1.4,-10,0,0),(1.6,0,0,0)),
        'right_arm':R((0,0,0,0),(.7,-30,0,-14),(.95,24,0,0),(1.6,0,0,0)),'left_arm':R((0,0,0,0),(.7,-30,0,14),(.95,24,0,0),(1.6,0,0,0)),
        'right_wing':R((0,0,0,0),(.7,0,-22,0),(1.0,0,6,0),(1.6,0,0,0)),'left_wing':R((0,0,0,0),(.7,0,22,0),(1.0,0,-6,0),(1.6,0,0,0))})
    name = f'unholy_summon_shadow_{level}'
    buf = io.BytesIO(); tex.save(buf,'PNG'); tex.save(D/f'{name}.png')
    json.dump(dict(meta=src['meta'],name=name,resolution=dict(width=SIZE,height=SIZE),elements=elements,outliner=root,animations=anims,
        textures=[dict(name=name+'.png',id='0',uuid=U(),uv_width=SIZE,uv_height=SIZE,width=SIZE,height=SIZE,source='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode())]),
        open(D/f'{name}.bbmodel','w'),separators=(',',':'))
    print(name,len(elements),'cubos',len(anims),'animacoes')
build(2); build(3)
