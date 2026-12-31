import re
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
    GLOWS = ('violet','vhi','p2','p3','eye2','eye3','iris')
    def paint(mat,w,h,light):
        x0,y0 = alloc(w,h); base = MAT[mat]; px = tex.load(); glow = mat in GLOWS or mat.startswith('px')
        for y in range(0,h,2):
            for x in range(0,w,2):
                c = base; v = light*random.choice((.82,.92,1,1,1.08,1.18))
                if mat in ('skin','bone') and random.random() < .12: c = MAT['rust']
                if mat == 'bone' and random.random() < .05: v *= .66
                if mat == 'horn' and (y//2) % 3 == 0: v *= .62
                if x == 0 or y == 0: v *= 1.1
                if x >= w-2 or y >= h-2: v *= .88
                if glow: v = random.choice((.96,1,1,1.05))
                if mat.startswith('px'): v = random.choice((.97,1,1,1.03))
                col = tuple(min(255,int(q*v)) for q in c)+(255,)
                for yy in range(y,min(h,y+2)):
                    for xx in range(x,min(w,x+2)): px[x0+xx,y0+yy] = col
        return [x0,y0,x0+w,y0+h]
    groups, elements, root = {}, [], []
    def group(name,pivot,parent=None):
        g = dict(name=('imp_'+name if re.match(r'(tail|ears|hair|eye|skin|fur|fem|masc|maskon|maskoff|breathon|cordon)', name.lower().replace('_','').replace(' ','').replace('-','')) else name),uuid=U(),origin=pivot,rotation=[0,0,0],children=[],isOpen=False)
        (groups[parent]['children'] if parent else root).append(g); groups[name] = g
    GL = ('violet','vhi','p2','p3','eye2','eye3','iris')
    def box(g,name,x0,x1,y0,y1,z0,z1,mat,rot=None,piv=None):
        if (mat in GL or mat.startswith('px')) and not name.startswith('glow'): name = 'glow_'+name
        if re.match(r'(tail|ears|hair|eye|skin|fur|fem|masc|maskon|maskoff|breathon|cordon)', name.lower().replace('_','').replace(' ','').replace('-','')): name = 'imp_'+name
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

    MAT.update(skin=(56,31,34), skin2=(72,40,42), dark=(34,19,23), rust=(92,38,28), wine=(104,34,40), bone=(112,68,62), plate=(92,62,56), horn=(70,50,44), memb=(74,38,44), cloth=(58,26,34), ringgold=(222,176,60), rope=(92,60,44), tip=(26,16,20), claw=(200,180,220), teeth=(196,174,150), mouth=(16,6,8),
        steel=(98,84,102), steel_dark=(54,44,60), steel_hi=(150,136,158), pdark=(66,32,118), violet=(150,72,240), vhi=(214,160,255), p2=(166,84,255), p3=(228,180,255), eye2=(255,196,40), iris=(255,132,20), eye3=(255,238,150), gold=(150,120,90), trim=(120,80,64), rivet=(120,100,96),
        dagdark=(21,16,30), dagdark2=(49,30,69), cord1=(80,56,46), cord2=(28,20,24), pxe=(209,130,255), pxb=(176,85,255), pxm=(150,60,235), pxd=(120,34,214), pxk=(88,26,170))
    SIDES = (('right',-1),('left',1)); L3 = False; random.seed(11); FLAMES = []; FL = []
    group('imp',[0,0,0]); group('body',[0,15,1],'imp')
    # ===== PELVE magra, cinto de corda e caveira de fivela
    box('body','pelvis',-2.3,2.3,13.6,16,-.4,2.5,'skin'); box('body','pelvis_dark',-1.4,1.4,13.9,15.6,-.75,-.4,'dark')
    for sd,s in SIDES:
        beam('body',f'hip_bone_{sd}',P(s,1.4,16.2,.2),P(s,3.2,14.6,1.2),.9,'bone'); box('body',f'hip_knob_{sd}',*mx(s,2.8,3.6),14,15.2,.6,1.8,'bone')
    box('body','belt',-2.7,2.7,15.4,16.1,-.9,2.9,'rope'); box('body','buckle_skull',-.8,.8,14.8,16.3,-1.6,-.9,'bone'); box('body','buckle_eye_l',-.55,-.15,15.4,15.8,-1.7,-1.6,'violet'); box('body','buckle_eye_r',.15,.55,15.4,15.8,-1.7,-1.6,'violet')
    for k,(x,ln) in enumerate(((-2,5),(-.7,7),(.7,6),(2,4.5))): box('body',f'loin_{k}',x-.6,x+.6,15.4-ln,15.4,-1.5,-1,'cloth'); box('body',f'loin_hem_{k}',x-.6,x+.6,15.4-ln-.4,15.4-ln+.2,-1.5,-1,'wine')
    # ===== TRONCO esqueletico: coluna, abdomen oco, pele colada, costelas expostas
    box('body','spine',-.55,.55,16,25.4,1.6,2.6,'bone')
    for i in range(10): box('body',f'vertebra_{i}',-.85,.85,16.1+i*.95,16.8+i*.95,2.6,3.4,'bone')
    box('body','abdomen_core',-1.5,1.5,16.2,19,-.2,1.6,'dark')
    for sd,s in SIDES:
        box('body',f'flank_{sd}',*mx(s,1.5,2.2),16.2,19,-.2,2,'skin')
        for i in range(3): box('body',f'ab_tendon_{sd}_{i}',*mx(s,.5,1.4),16.4+i*.9,17+i*.9,-.5,-.2,'skin2')
    box('body','chest_core',-2,2,18.8,24.8,-.6,1.7,'dark'); box('body','core_fire',-.8,.8,20.6,22.4,-.66,-.55,'violet')
    for i,w in enumerate((1.9,2.3,2.6,2.7,2.5,2.1)):
        y = 18.9+i*1.0
        for sd,s in SIDES:
            box('body',f'rib_front_{sd}_{i}',*mx(s,.5,w),y,y+.62,-1.4,-.8,'bone'); box('body',f'rib_side_{sd}_{i}',*mx(s,w-.55,w+.25),y,y+.62,-.9,1.8,'bone'); box('body',f'rib_back_{sd}_{i}',*mx(s,.4,w-.5),y+.05,y+.55,1.5,1.9,'bone')
    for sd,s in SIDES: box('body',f'chest_skin_{sd}',*mx(s,1.6,2.3),18.7,24.9,.3,1.5,'skin')
    box('body','sternum',-.45,.45,19,24.6,-1.9,-1.4,'bone')
    for sd,s in SIDES: beam('body',f'clavicle_{sd}',P(s,.3,24.5,-1),P(s,4.2,24.9,.2),.8,'bone'); beam('body',f'neck_tendon_{sd}',P(s,.7,25,-.8),P(s,1.6,28,-.2),.55,'skin2')
    box('body','neck',-.9,.9,25,28,-1.2,.8,'skin')
    # ===== CACHECOL: anel no pescoco + pontas pendentes com fisica (grupos dangle_*, pendulo pelo pivo)
    box('body','scarf_ring',-2.5,2.5,25,26.8,-2.2,1.8,'wine'); box('body','scarf_ring_trim',-2.6,2.6,25.9,26.3,-2.3,1.9,'cloth'); box('body','scarf_knot',-1.1,1.1,24,25.6,-2.7,-2,'wine')
    for k,(px,pz,ln,wd) in enumerate(((-1.7,-2.4,6.5,1.4),(1.0,-2.4,4.5,1.2),(-1.5,2.2,8.5,1.5),(1.4,2.2,6.5,1.3))):
        gname = f'dangle_scarf_{k}'; group(gname,[px,25.4,pz],'body')
        for j in range(int(ln)):
            box(gname,f'scarf_{k}_seg_{j}',px-wd/2,px+wd/2,25.2-j-.9,25.4-j,pz-.35,pz+.35,'wine' if j%3 else 'cloth')
        box(gname,f'scarf_{k}_hem',px-wd/2,px+wd/2,25.2-ln-.5,25.2-ln+.2,pz-.35,pz+.35,'cloth')
    group('head',[0,26.5,0],'body')
    box('head','skull',-3.4,3.4,28,35,-3.6,2.4,'skin'); box('head','skull_top',-3,3,34.8,35.5,-3.1,1.9,'skin2'); box('head','skull_back',-3,3,28.6,34.4,2.4,3,'dark')
    for sd,s in SIDES:
        box('head',f'sunken_cheek_{sd}',*mx(s,1.5,3.4),29,30.7,-3.75,-3.6,'dark'); box('head',f'cheekbone_{sd}',*mx(s,2.3,3.8),30.4,31.4,-4.05,-3.5,'bone')
        box('head',f'socket_{sd}',*mx(s,.4,3.3),31,33.2,-3.9,-3.6,'mouth',[0,0,20*s]); ex = 1.85*s
        group(f'eye_{sd}',[ex,32.05,-4],'head'); group(f'iris_{sd}',[ex,32.05,-4.05],f'eye_{sd}'); group(f'pupil_{sd}',[ex,32.05,-4.1],f'iris_{sd}')
        box(f'eye_{sd}',f'eye_{sd}_cube',*mx(s,.7,3),31.4,32.7,-4.05,-3.9,'eye2',[0,0,20*s]); box(f'iris_{sd}',f'iris_{sd}_cube',*mx(s,1.2,2.5),31.6,32.5,-4.15,-4.05,'iris',[0,0,20*s]); box(f'pupil_{sd}',f'pupil_{sd}_cube',*mx(s,1.65,2.05),31.5,32.6,-4.24,-4.15,'tip',[0,0,20*s])
        box('head',f'brow_{sd}',*mx(s,.2,3.7),32.8,33.8,-4.3,-3.8,'plate',[0,0,26*s]); box('head',f'horn_base_{sd}',*mx(s,1.3,3.6),35.2,36.6,-2.4,.6,'dark')
        box('head',f'ear_a_{sd}',*mx(s,3.5,4.8),30.4,32.8,-.8,0,'dark',[0,0,-10*s]); box('head',f'ear_b_{sd}',*mx(s,4.6,5.8),31.8,34.8,-.8,0,'skin2',[0,0,-22*s])
        beam('head',f'fang_up_{sd}',P(s,2.2,30,-4),P(s,2.3,27.8,-4.2),.9,'teeth')
        # CHIFRE menor e curvo para tras: base grossa, aneis de osso, cristas e ponta roxa
        pts = [(2.3,35.6,-1),(3.3,36.8,-1.2),(4.5,37.9,-1),(5.7,39,-.5),(6.7,40.4,.2),(7.3,42,.9),(7.4,43.6,1.7)]; ws = [3.0,2.7,2.3,1.9,1.5,1.1]
        for i in range(6):
            beam('head',f'horn_{sd}_{i}',P(s,*pts[i]),P(s,*pts[i+1]),ws[i],'violet' if i == 5 else 'horn')
            mid = [(pts[i][k]+pts[i+1][k])/2 for k in range(3)]
            if i < 5:
                box('head',f'horn_ridge_a_{sd}_{i}',*mx(s,mid[0]-ws[i]/2-.3,mid[0]-ws[i]/2+.2),mid[1]-.45,mid[1]+.45,mid[2]-.45,mid[2]+.45,'bone'); box('head',f'horn_ridge_b_{sd}_{i}',*mx(s,mid[0]+ws[i]/2-.2,mid[0]+ws[i]/2+.3),mid[1]-.45,mid[1]+.45,mid[2]-.45,mid[2]+.45,'bone')
            if i in (1,3):
                rc = [pts[i][k]+(pts[i+1][k]-pts[i][k])*.42 for k in range(3)]; box('head',f'horn_gem_{sd}_{i}',*mx(s,rc[0]-.5,rc[0]+.5),rc[1]-.5,rc[1]+.5,rc[2]-ws[i]/2-.75,rc[2]-ws[i]/2-.25,'violet')
                beam('head',f'horn_ring_{sd}_{i}',P(s,*[pts[i][k]+(pts[i+1][k]-pts[i][k])*.2 for k in range(3)]),P(s,*[pts[i][k]+(pts[i+1][k]-pts[i][k])*.65 for k in range(3)]),ws[i]+.9,'ringgold')
        box('head',f'horn_collar_{sd}',*mx(s,1.1,3.8),35.3,36.3,-2.3,.3,'ringgold'); box('head',f'horn_collar_gem_{sd}',*mx(s,1.9,2.9),35.5,36.1,-2.5,-2.3,'violet')
        beam('head',f'horn_low_a_{sd}',P(s,3.4,33.2,.2),P(s,5.2,32.8,2.2),1.5,'horn'); beam('head',f'horn_low_b_{sd}',P(s,5.2,32.8,2.2),P(s,6.4,33.8,3.8),.9,'bone')
    box('head','nose',-.55,.55,30,32,-4.05,-3.7,'dark'); box('head','nose_tip',-.8,.8,29.8,30.6,-4.2,-3.85,'bone'); box('head','nostril_l',-.55,-.2,30.1,30.5,-4.25,-4.2,'mouth'); box('head','nostril_r',.2,.55,30.1,30.5,-4.25,-4.2,'mouth')
    box('head','mouth_back',-2.9,2.9,28.4,30,-3.95,-3.6,'mouth')
    for i in range(7): h = 1.5 if i in (0,6) else (1 if i%2 else .7); box('head',f'tooth_up_{i}',-2.7+i*.8,-2.2+i*.8,30-h,30.05,-4.05,-3.75,'teeth')
    group('jaw',[0,28,-1.5],'head'); box('jaw','jaw_main',-2.5,2.5,26.8,28.3,-3.7,-.6,'skin'); box('jaw','chin',-1.2,1.2,26,27,-3.8,-2.6,'bone')
    for i in range(6): h = 1.3 if i in (0,5) else (.9 if i%2 else .6); box('jaw',f'tooth_lo_{i}',-2.3+i*.9,-1.8+i*.9,28.3,28.3+h,-3.9,-3.55,'teeth')
    # ===== BRACOS finos (osso aparente) + ADAGAS MODULARES: cabo, guarda, pomo e lamina em pixel art 3D
    for sd,s in SIDES:
        a = f'{sd}_arm'; f = f'{sd}_forearm'
        group(a,[4.2*s,24.6,.6],'body'); group(f,[6*s,18,1.4],a)
        box(a,f'{sd}_shoulder_knob',*mx(s,3.6,5.2),23.6,25.2,-.6,1.8,'bone'); beam(a,f'{sd}_humerus',P(s,4.5,24,.6),P(s,5.9,18.4,1.3),.8,'bone'); beam(a,f'{sd}_bicep',P(s,4.7,23,.7),P(s,5.6,20,1.1),1.35,'skin')
        box(f,f'{sd}_elbow_knob',*mx(s,5.2,6.9),17.2,18.8,.5,2.3,'bone'); beam(f,f'{sd}_elbow_spike',P(s,6.2,18,2.2),P(s,6.8,18.9,3.9),.9,'bone')
        beam(f,f'{sd}_radius',P(s,5.6,17.4,1.1),P(s,6.4,11.8,-.4),.55,'bone'); beam(f,f'{sd}_ulna',P(s,6.5,17.4,1.6),P(s,7.3,11.8,.2),.55,'bone'); beam(f,f'{sd}_forearm_skin',P(s,6.05,15.4,.5),P(s,6.8,13,-.2),1.3,'skin')
        box(f,f'{sd}_wrist_knob',*mx(s,5.8,7.9),11.5,12.6,-1.8,.2,'bone')
        sg = f'dagger_{sd[0]}'; group(sg,[6.9*s,10.6,-1],f); groups[sg]['rotation'] = [-85,0,0]; groups[f]['rotation'] = [80,0,0]; c = 6.9; O = [6.9*s,10.6,-1]
        # MAO que SEGURA a adaga: palma curta, 3 dedos na frente do cabo, pontas atras com garras, polegar por cima
        box(sg,f'{sg}_palm',*mx(s,c-.85,c+.85),9.4,11.8,-1.75,-.25,'skin')
        for k in range(3):
            y0 = 9.5+k*.78; box(sg,f'{sg}_finger_{k}',*mx(s,c-.8,c+.8),y0,y0+.68,-2.45,-1.75,'skin'); box(sg,f'{sg}_knuckle_{k}',*mx(s,c-.65,c+.65),y0+.08,y0+.6,-2.6,-2.45,'bone')
            box(sg,f'{sg}_fingertip_{k}',*mx(s,c-.8,c+.8),y0,y0+.68,-.25,.45,'skin'); box(sg,f'{sg}_claw_{k}',*mx(s,c-.35,c+.35),y0+.1,y0+.58,.45,1.4,'claw')
        box(sg,f'{sg}_thumb',*mx(s,c-.6,c+.6),11.6,12.3,-2,-1,'skin')
        for nm in ('pommel','grip','guard','blade','fire'): group(f'{sg}_{nm}',O,sg)
        box(f'{sg}_pommel',f'{sg}_pommel_cube',*mx(s,c-.75,c+.75),6.9,7.9,-1.75,-.25,'dagdark2'); box(f'{sg}_pommel',f'{sg}_pommel_gem',*mx(s,c-.35,c+.35),7.1,7.7,-1.85,-1.75,'violet')
        for k in range(6): box(f'{sg}_grip',f'{sg}_grip_{k}',*mx(s,c-.4,c+.4),7.9+k*.8,8.7+k*.8,-1.4,-.6,'cord1' if k%2 == 0 else 'cord2')
        box(f'{sg}_guard',f'{sg}_guard_bar',*mx(s,c-1.7,c+1.7),12.7,13.4,-1.75,-.25,'dagdark2'); box(f'{sg}_guard',f'{sg}_guard_gem',*mx(s,c-.4,c+.4),12.8,13.3,-1.85,-1.75,'violet')
        for e_ in (-1,1):
            a_,b_ = (c+1.2,c+1.7) if e_ > 0 else (c-1.7,c-1.2); box(f'{sg}_guard',f'{sg}_guard_tip_{e_}',*mx(s,a_,b_),13.4,14.1,-1.6,-.4,'dagdark')
        # LAMINA normal de aco, adaga larga de assassino em pixel art 3D
        bw = [3,5,5,5,5,5,5,3,3,3,1,1,1]; ux,uy,y0b = .5,.62,13.4
        for r,w_ in enumerate(bw):
            for k in range(w_):
                ci = k-(w_-1)/2; m = 'steel_hi' if abs(ci) < .1 else ('steel' if abs(ci) < 1.1 else 'steel_dark')
                if r == 0: m = 'steel_dark'
                if r == 12: m = 'steel_hi'
                box(f'{sg}_blade',f'{sg}_px_{r}_{k}',*mx(s,c+(ci-.5)*ux,c+(ci+.5)*ux),y0b+r*uy,y0b+(r+1)*uy,-1.15,-.85,m)
        # FOGO 2D animado (4 quadros em sprite) rodeando a lamina, sem cobri-la
        names = []
        for fk in range(4):
            gname = f'{sg}_flame_f{fk}'; group(gname,O,f'{sg}_fire'); groups[gname]['origin'] = [c*s,y0b,-1]; names.append(gname)
            for r in range(1,17):
                bwr = bw[r] if r < 13 else 0
                for side in (-1,1):
                    ext = 0 if r > 13 else max(0,int(round(1.3+1.1*math.sin(r*.8+fk*1.7+side)))-(1 if r > 9 else 0))
                    for e_ in range(ext):
                        ci = side*((bwr-1)/2+1+e_) if bwr else side*(.5+e_)*0
                        if bwr == 0: continue
                        m = 'pxd' if e_ == 0 else ('pxb' if e_ == 1 else 'pxe')
                        if r < 3: m = 'pxk' if e_ == 0 else 'pxd'
                        box(gname,f'{gname}_s_{r}_{side}_{e_}',*mx(s,c+(ci-.5)*ux,c+(ci+.5)*ux),y0b+r*uy,y0b+(r+1)*uy,-1.15,-.85,m)
                if r >= 10:   # lingua de fogo sobre a ponta, oscilando por quadro
                    top = int(round(2.2+1.6*math.sin(fk*1.9+r*.4)))
                    if r-10 < top:
                        lean = int(round(math.sin(fk*1.6+r*.5)*1.2))
                        for e_ in range(2 if r-10 < top-2 else 1): box(gname,f'{gname}_t_{r}_{e_}',*mx(s,c+(lean+e_*.7-.5)*ux,c+(lean+e_*.7+.5)*ux),y0b+(r+3)*uy,y0b+(r+4)*uy,-1.15,-.85,'pxe' if r-10 >= top-1 else 'pxb')
            for em in range(5):
                ex_ = (em*37+fk*11)%9/9*2.4-1.2; er_ = 4+(em*53+fk*29)%9; ez_ = ((em*17+fk*7)%5-2)*.22
                box(gname,f'{gname}_ember_{em}',*mx(s,c+ex_-.14,c+ex_+.14),y0b+er_*uy,y0b+er_*uy+.28,-1+ez_-.14,-1+ez_+.14,'pxe' if em%2 else 'pxb')
        FL.append(names)
    # ===== PERNAS finas, digitigradas, com ossos aparentes
    for sd,s in SIDES:
        g = f'{sd}_leg'; group(g,[1.9*s,15,1],'imp')
        beam(g,f'{sd}_thigh_bone',P(s,1.9,15,1),P(s,2.7,8.8,-1.4),.8,'bone'); beam(g,f'{sd}_thigh_skin',P(s,2,14.4,.6),P(s,2.6,10.2,-.9),2.0,'skin2'); box(g,f'{sd}_hip_joint',*mx(s,1.2,2.8),14.4,15.6,.2,1.8,'bone')
        box(g,f'{sd}_knee_knob',*mx(s,2,3.4),8,9.6,-2.2,-.6,'bone'); beam(g,f'{sd}_knee_spike',P(s,2.7,8.8,-2.2),P(s,2.7,9.4,-3.6),.8,'bone')
        beam(g,f'{sd}_shin_bone',P(s,2.7,8.8,-1.4),P(s,2.9,2.8,2),.7,'bone'); beam(g,f'{sd}_shin_skin',P(s,2.75,8.2,-.9),P(s,2.9,4.2,1.3),1.6,'skin2'); box(g,f'{sd}_ankle_knob',*mx(s,2.2,3.6),1.0,3.0,.9,2.5,'bone'); box(g,f'{sd}_foot_heel',*mx(s,2,3.8),0,1.5,.6,2.8,'skin2'); box(g,f'{sd}_foot_arch',*mx(s,2.1,3.7),0,1.1,-1.2,.6,'skin'); box(g,f'{sd}_foot_top',*mx(s,2.1,3.7),1.1,1.6,-.8,1.8,'plate')
        beam(g,f'{sd}_heel_spur',P(s,2.9,2.4,2.4),P(s,2.9,3.6,4),.7,'bone')
        for i,x in enumerate((2.2,2.9,3.6)): box(g,f'{sd}_toe_{i}',*mx(s,x-.32,x+.32),0,.9,-3,-1.2,'bone'); box(g,f'{sd}_toe_claw_{i}',*mx(s,x-.2,x+.2),0,.55,-3.9,-3,'claw')
    # ===== ASAS de morcego segmentadas (ossos com juntas, membrana vinho-roxo rasgada)
    f_ = 1.5; nrib = 4; PV = (1.8,23.4,3)
    S = lambda x,y,z: (PV[0]+(x-PV[0])*f_, PV[1]+(y-PV[1])*f_, z)
    cols = ((2,21,23.4),(3,19.6,24.6),(4,21.4,25.8),(5,18.8,26.8),(6,20.6,27.2),(7,19.4,27.8),(8,18,28),(9,20.4,27.8),(10,19.6,27.4),(11,21.8,27),(12,20,26.4),(13,23,25.6),(14,22.4,24.6))
    sc_ = [(PV[0]+(x-PV[0])*f_, PV[1]+(lo-PV[1])*f_, PV[1]+(hi-PV[1])*f_) for x,lo,hi in cols]
    def interp(x,i):
        for k in range(len(sc_)-1):
            if sc_[k][0] <= x <= sc_[k+1][0]:
                t = (x-sc_[k][0])/(sc_[k+1][0]-sc_[k][0]); return sc_[k][i]*(1-t)+sc_[k+1][i]*t
        return sc_[-1][i]
    tipx = S(8,28.4,4)[0]
    for sd,s in SIDES:
        w = f'{sd}_wing'; t = w+'_tip'; tp = S(8,28.4,4)
        group(w,[1.8*s,23.4,3],'body'); group(t,[tp[0]*s,tp[1],4],w)
        p1 = S(1.8,23,3.2); p2 = S(5,27,3.8)
        box(w,f'{w}_joint0',*mx(s,p1[0]-.7,p1[0]+.7),p1[1]-.7,p1[1]+.7,2.4,4,'bone'); beam(w,f'{w}_arm',P(s,*p1),P(s,*p2),1.4,'plate'); box(w,f'{w}_joint1',*mx(s,p2[0]-.8,p2[0]+.8),p2[1]-.8,p2[1]+.8,3,4.6,'bone')
        beam(w,f'{w}_arm2',P(s,*p2),P(s,tp[0],tp[1],4),1.2,'plate'); box(t,f'{w}_wrist',*mx(s,tp[0]-1,tp[0]+1),tp[1]-1,tp[1]+1,3,5,'bone')
        beam(t,f'{w}_claw',P(s,tp[0],tp[1]+.6,4),P(s,tp[0]+.5,tp[1]+4,3.7),.9,'bone'); beam(t,f'{w}_claw2',P(s,tp[0]+.5,tp[1]+4,3.7),P(s,tp[0]+1.8,tp[1]+5.4,3.4),.6,'bone')
        ends = [S(13.8,25,4.2),S(12.4,21,4.2),S(10.2,18.6,4.2),S(7.8,17.4,4.2)][:nrib]
        for i,en in enumerate(ends):
            beam(t,f'{w}_rib_{i}',P(s,tp[0],tp[1],4),P(s,*en),.8,'bone')
            for q in (.35,.68): box(t,f'{w}_rib_{i}_j{int(q*10)}',*mx(s,tp[0]+(en[0]-tp[0])*q-.55,tp[0]+(en[0]-tp[0])*q+.55),tp[1]+(en[1]-tp[1])*q-.55,tp[1]+(en[1]-tp[1])*q+.55,3.6,4.8,'plate')
            box(t,f'{w}_rib_{i}_tip',*mx(s,en[0]-.4,en[0]+.4),en[1]-.7,en[1]+.2,3.9,4.5,'bone')
        xi = 2.0
        while xi < sc_[-1][0]:
            g_ = w if xi < tipx else t; lo,hi = interp(xi,1),interp(xi,2); rag = random.choice((.8,1.6,2.4,3.2))
            box(g_,f'{w}_web_{int(xi*10)}',*mx(s,xi,xi+1),lo,hi,4,4.3,'memb'); box(g_,f'{w}_rag_{int(xi*10)}',*mx(s,xi+.1,xi+.9),lo-rag,lo,4,4.3,'memb')
            xi += 1
    # ===== CAUDA: corrente de blocos com espinhos, terminando em gancho curvo
    path = [(14.6,2.8),(12.8,4.4),(11,6.2),(9.2,8),(7.4,10),(5.8,11.8),(4.4,13.4),(3.9,15.4),(3.8,17.4),(4.2,19.4),(5.2,21.2),(6.8,22.5),(8.8,23.2),(10.8,22.8),(12.2,21.4)]
    pivs = [(0,14.6,2.8),(0,11,6.2),(0,7.4,10),(0,4.4,13.4)]; prev = 'body'
    for i,n in enumerate('abcd'):
        g = f'imp_tail_{n}'; group(g,list(pivs[i]),prev); prev = g
    for i in range(len(path)-1):
        g = 'imp_tail_'+'abcd'[min(3,i//2)]; (y0,z0),(y1,z1) = path[i],path[i+1]; w = max(.8,1.7-i*.08); last = i >= len(path)-4
        beam(g,f'tail_seg_{i}',(0,y0,z0),(0,y1,z1),w,'violet' if i == len(path)-2 else 'bone')
        box(g,f'tail_joint_{i}',-w/2-.25,w/2+.25,y0-.5,y0+.5,z0-w/2-.25,z0+w/2+.25,'skin')
        dy,dz = y1-y0,z1-z0; ln = math.hypot(dy,dz); ny,nz = dz/ln,-dy/ln
        if not last:
            mY,mZ = (y0+y1)/2+ny*w/2,(z0+z1)/2+nz*w/2; beam(g,f'tail_spike_{i}',(0,mY,mZ),(0,mY+ny*(2.2-i*.08),mZ+nz*(2.2-i*.08)),.8,'bone')
            for sx in (-1,1): beam(g,f'tail_spike_s{sx}_{i}',(sx*w/2,(y0+y1)/2,(z0+z1)/2),(sx*(w/2+1.3),(y0+y1)/2+ny*.5,(z0+z1)/2+nz*.5),.55,'bone')
    beam(prev,'tail_claw',(0,12.2,21.4),(0,14.8,19.8),.9,'claw'); beam(prev,'tail_claw_tip',(0,14.8,19.8),(0,16,18.2),.5,'vhi')
    box('body','tail_root',-1.1,1.1,13.4,15.8,1.2,3.6,'skin2'); box(prev,'tail_gem',-.45,.45,10.6,11.6,22.4,23.4,'violet')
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
            an['animators'][groups[gname]['uuid']] = dict(name=groups[gname]['name'],type='bone',keyframes=kfs)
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
    anims[:] = [a_ for a_ in anims if a_['name'] not in ('attack','slash')]
    clip('attack',0.8,{'body':R((0,0,0,0),(.16,-8,16,0),(.32,14,-18,0),(.5,6,-8,0),(.62,-6,14,0),(.8,0,0,0)),
        'right_arm':R((0,0,0,0),(.16,55,22,0),(.32,-15,-25,0),(.5,5,-8,0),(.8,0,0,0)),'right_forearm':R((0,0,0,0),(.16,15,0,0),(.32,-25,0,0),(.8,0,0,0)),
        'left_arm':R((0,0,0,0),(.3,55,-22,0),(.46,-15,25,0),(.62,5,8,0),(.8,0,0,0)),'left_forearm':R((0,0,0,0),(.3,15,0,0),(.46,-25,0,0),(.8,0,0,0)),
        'head':R((0,0,0,0),(.16,-6,8,0),(.32,8,-10,0),(.8,0,0,0)),'right_wing':R((0,0,0,0),(.16,0,-24,0),(.4,0,8,0),(.8,0,0,0)),'left_wing':R((0,0,0,0),(.3,0,24,0),(.55,0,-8,0),(.8,0,0,0))})
    clip('slash',1.0,{'body':R((0,0,0,0),(.35,-10,0,0),(.55,16,0,0),(1,0,0,0)),
        'right_arm':R((0,0,0,0),(.35,58,30,0),(.55,-18,-32,0),(.75,0,-10,0),(1,0,0,0)),'right_forearm':R((0,0,0,0),(.35,15,0,0),(.55,-28,0,0),(1,0,0,0)),
        'left_arm':R((0,0,0,0),(.35,58,-30,0),(.55,-18,32,0),(.75,0,10,0),(1,0,0,0)),'left_forearm':R((0,0,0,0),(.35,15,0,0),(.55,-28,0,0),(1,0,0,0)),
        'head':R((0,0,0,0),(.35,-8,0,0),(.55,10,0,0),(1,0,0,0)),'right_wing':R((0,0,0,0),(.35,0,-28,0),(.6,0,10,0),(1,0,0,0)),'left_wing':R((0,0,0,0),(.35,0,28,0),(.6,0,-10,0),(1,0,0,0))})
    def addk(an_name,gname,ch,keys,ip='catmullrom'):
        an = [a_ for a_ in anims if a_['name'] == an_name][0]; ent = an['animators'].setdefault(groups[gname]['uuid'],dict(name=groups[gname]['name'],type='bone',keyframes=[]))
        for tm,x,y,z in keys: ent['keyframes'].append(dict(channel=ch,uuid=U(),time=tm,interpolation=ip,data_points=[dict(x=x,y=y,z=z)]))
    for nm in ('blink','blink2'): [a_ for a_ in anims if a_['name'] == nm][0]['animators'] = {}
    for sd in ('right','left'):
        addk('blink',f'eye_{sd}','scale',[(0,1,1,1),(.08,1,.08,1),(.2,1,1,1)])
        addk('blink2',f'eye_{sd}','scale',[(0,1,1,1),(.08,1,.08,1),(.2,1,1,1),(.3,1,1,1),(.38,1,.08,1),(.55,1,1,1)])
    anims.append(dict(uuid=U(),name='lookaround',length=2.0,loop='once',animators={}))
    for sd in ('right','left'):
        addk('lookaround',f'pupil_{sd}','position',[(0,0,0,0),(.4,-.45,0,0),(.9,-.45,0,0),(1.2,.45,0,0),(1.6,.45,0,0),(2,0,0,0)]); addk('lookaround',f'iris_{sd}','position',[(0,0,0,0),(.4,-.25,0,0),(.9,-.25,0,0),(1.2,.25,0,0),(1.6,.25,0,0),(2,0,0,0)])
    pat_ = (1,1.07,.94,1.1,.92,1.08,.96,1.05)
    for a_ in list(anims):
        if a_['name'] in ('blink','blink2','lookaround'): continue
        if a_['name'] in ('death','emerge'):
            for names in FL:
                for fk,gn in enumerate(names): addk(a_['name'],gn,'scale',[(0,int(fk==0),int(fk==0),int(fk==0)),(a_['length'],int(fk==0),int(fk==0),int(fk==0))])
            continue
        L_ = a_['length']; n_ = max(4,int(round(L_/.12/4))*4); st_ = L_/n_
        for names in FL:
            for fk,gn in enumerate(names):
                ks = []
                for i in range(n_):
                    v_ = int(i%4 == fk); ks += [(round(i*st_,3),v_,v_,v_),(round((i+1)*st_-.001,3),v_,v_,v_)]
                addk(a_['name'],gn,'scale',ks,'linear')
        for sd in ('right','left'):
            addk(a_['name'],f'pupil_{sd}','scale',[(0,1,1,1),(L_/2,.75,1,1),(L_,1,1,1)]); addk(a_['name'],f'iris_{sd}','scale',[(0,1,1,1),(L_/2,1.12,1.12,1),(L_,1,1,1)])
            if a_['name'] == 'idle': addk('idle',f'pupil_{sd}','position',[(0,0,0,0),(1.2,-.4,0,0),(2.4,-.4,0,0),(3,.4,0,0),(4,.4,0,0),(4.8,0,0,0)])
    K2 = 1.15
    for e in elements:
        for kk in ('from','to','origin'): e[kk] = [v*K2 for v in e[kk]]
    for g in groups.values(): g['origin'] = [v*K2 for v in g['origin']]
    name = f'unholy_summon_shadow_{level}'
    buf = io.BytesIO(); tex.save(buf,'PNG'); tex.save(D/f'{name}.png')
    json.dump(dict(meta=src['meta'],name=name,resolution=dict(width=SIZE,height=SIZE),elements=elements,outliner=root,animations=anims,
        textures=[dict(name=name+'.png',id='0',uuid=U(),uv_width=SIZE,uv_height=SIZE,width=SIZE,height=SIZE,source='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode())]),
        open(D/f'{name}.bbmodel','w'),separators=(',',':'))
    print(name,len(elements),'cubos',len(anims),'animacoes')
build(2)
