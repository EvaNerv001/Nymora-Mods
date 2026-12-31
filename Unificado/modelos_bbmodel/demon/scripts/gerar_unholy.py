"""Gera o Portal Profano (circulo no chao) e o Diabrete: unholy_portal/unholy_summon .bbmodel + .png"""
import json, math, uuid, random, io, base64, pathlib
from PIL import Image, ImageDraw
OUT = pathlib.Path(__file__).resolve().parent.parent
random.seed(7)
U = lambda: str(uuid.UUID(int=random.getrandbits(128)))

class Model:
    def __init__(s, size): s.size, s.el, s.groups, s.root, s.anims = size, [], {}, [], []
    def group(s, name, pivot, parent=None):
        g = dict(name=name, uuid=U(), origin=pivot, rotation=[0,0,0], children=[], isOpen=False)
        (s.groups[parent]['children'] if parent else s.root).append(g); s.groups[name] = g
    def cube(s, g, name, a, b, faces, rot=None, piv=None):
        e = dict(name=name, uuid=U(), type='cube', box_uv=False, from_=a, to=b, origin=piv or [(a[i]+b[i])/2 for i in range(3)], rotation=rot or [0,0,0],
                 faces={k: ({'uv': faces[k], 'texture': 0} if k in faces else {'uv':[0,0,0,0], 'texture': None}) for k in 'north south east west up down'.split()})
        e['from'] = e.pop('from_'); s.el.append(e); s.groups[g]['children'].append(e['uuid'])
    def anim(s, name, length, loop, tracks):
        an = {}
        for g, ch in tracks.items():
            kf = [dict(channel=c, uuid=U(), time=t, interpolation='catmullrom', data_points=[dict(x=v[0], y=v[1], z=v[2])]) for c, ks in ch.items() for t, v in ks]
            an[s.groups[g]['uuid']] = dict(name=g, type='bone', keyframes=kf)
        s.anims.append(dict(uuid=U(), name=name, length=length, loop='loop' if loop else 'once', animators=an))
    def save(s, name, img):
        img.save(OUT/f'{name}.png'); b = io.BytesIO(); img.save(b, 'PNG')
        json.dump(dict(meta=dict(format_version='4.5', model_format='free', box_uv=False), name=name, resolution=dict(width=s.size, height=s.size),
            elements=s.el, outliner=s.root, animations=s.anims,
            textures=[dict(name=name+'.png', id='0', uuid=U(), uv_width=s.size, uv_height=s.size, source='data:image/png;base64,'+base64.b64encode(b.getvalue()).decode())]),
            open(OUT/f'{name}.bbmodel','w'))

# ================= CIRCULO =================
RED, HOT, DARK, BLK, GRAY = (150,14,34,255), (255,58,52,255), (62,6,18,255), (14,6,10,255), (58,48,54,255)
tex = Image.new('RGBA', (256,256))
def ring(d, r, c, w=1): d.ellipse((64-r,64-r,63+r,63+r), outline=c, width=w)
def polar(r, a): return (64+r*math.cos(a), 64+r*math.sin(a))
def glyph(d, r, a, c):  # inscricao ficticia 3x5, acompanha a curva
    cx, cy = polar(r, a); ux, uy = -math.sin(a), math.cos(a); vx, vy = math.cos(a), math.sin(a)
    P = [(i, j) for i in (-1,0,1) for j in (-2,-1,0,1,2)]
    for i, j in random.sample(P, 7): d.point((round(cx+ux*i+vx*j), round(cy+uy*i+vy*j)), fill=c)
base = Image.new('RGBA', (128,128)); d = ImageDraw.Draw(base)
d.ellipse((3,3,124,124), fill=(14,6,10,215))
for r, c, w in ((61,BLK,2),(59,RED,2),(48,GRAY,1),(46,RED,1),(36,RED,2),(11,DARK,1)): ring(d, r, c, w)
for k in range(16):
    a = k*math.pi/8; d.polygon([polar(64,a), polar(58,a-.07), polar(54,a), polar(58,a+.07)], fill=BLK, outline=RED)
for _ in range(260):
    x, y = polar(random.uniform(8,56), random.uniform(0,6.3)); d.point((x,y), fill=random.choice((DARK,GRAY,BLK)))
tex.paste(base, (0,0))
star = Image.new('RGBA', (128,128)); d = ImageDraw.Draw(star)
V = [polar(35, math.pi/2 + k*4*math.pi/5) for k in range(5)]
for w, c in ((5,DARK),(3,HOT),(1,(255,170,140,255))): d.line(V+V[:2], fill=c, width=w, joint='curve')
d.ellipse((57,60,71,68), outline=HOT); d.ellipse((62,62,66,66), fill=HOT)
for x, y in V: d.ellipse((x-3,y-3,x+3,y+3), fill=BLK, outline=HOT)
tex.paste(star, (128,0))
runes = Image.new('RGBA', (128,128)); d = ImageDraw.Draw(runes)
for k in range(44): glyph(d, 53, k*math.tau/44, HOT)
for k in range(26): glyph(d, 41, k*math.tau/26, (214,30,46,255))
for k in range(5):
    a = math.pi/2 + math.pi/5 + k*math.tau/5; x, y = polar(26, a)
    d.polygon([(x,y-4),(x+3,y+2),(x-3,y+2)], outline=HOT); d.line((x,y-1,x,y+4), fill=HOT)
tex.paste(runes, (0,128))
d = ImageDraw.Draw(tex)
def flame(ox, ph):                                    # 24x40: linguas de fogo com borda irregular
    for y in range(40):
        h = (39-y)/39
        for x in range(24):
            best = 9
            for cx, top, wd in ((12,1.0,7.5),(6,.55,4),(18,.68,4)):
                if h > top: continue
                q = h/top; c = cx + math.sin(q*5.5+ph+cx)*2.6*q; w = wd*(1-q)**.8*(.75+.5*math.sin(min(1,q*2.2)*math.pi/2))
                if w > .3: best = min(best, abs(x+.5-c)/w)
            if best < 1:
                heat = (1-best)*(1-h*.8)
                col = (255,214,150,255) if heat > .68 else (255,96,40,255) if heat > .45 else (214,18,36,245) if heat > .22 else (112,4,26,225) if heat > .07 else (26,2,12,200)
                d.point((ox+x, 160+y), fill=col)
for i in range(3): flame(i*24+128, i*2.1)
d.polygon([(151,128),(156,136),(151,143),(146,136)], fill=BLK, outline=HOT); d.line((151,132,151,139), fill=HOT)

m = Model(256)
for g in ('circle','star','runes','flames','shards'): m.group(g, [0,0,0])
for i in range(3): m.group(f'frame{i}', [0,0,0], 'flames')
def plane(g, y, u, v): m.cube(g, g, [-24,y,-24], [24,y,24], {'up':[u,v,u+128,v+128]})
plane('circle', .20, 0, 0); plane('star', .30, 128, 0); plane('runes', .40, 0, 128)
for k in range(14):
    a = k*math.tau/14; x, z, h, w = round(21.5*math.cos(a),2), round(21.5*math.sin(a),2), 8 if k%2 else 13, 3 if k%2 else 4
    for i in range(3):
        u = 128 + ((i+k)%3)*24; f = [u,160,u+24,200]
        for yaw in (45,-45):
            m.cube(f'frame{i}', f'flame_{k}_{i}', [x-w,.4,z], [x+w,h,z], {'north':f,'south':f}, [0,yaw,0], [x,0,z])
for k in range(5):
    a = k*math.tau/5; x, z = round(15*math.cos(a),2), round(15*math.sin(a),2); f = [144,128,160,144]
    m.cube('shards', f'shard_{k}', [x-2,7,z], [x+2,11,z], {'north':f,'south':f}, [0,-k*72+90,0], [x,9,z])
O, I, Z = [1,1,1], [0,0,0], [0,0,0]
S = lambda *k: [(t, [a,b,a]) for t, a, b in k]
R = lambda *k: [(t, [0,y,0]) for t, y in k]
m.anim('activation', 1.2, False, {'circle':{'scale':S((0,0,1),(.5,1.06,1),(.7,1,1)), 'rotation':R((0,-90),(1.2,0))},
    'star':{'scale':S((0,0,1),(.3,0,1),(.9,1,1))}, 'runes':{'scale':S((0,0,1),(.55,0,1),(1.2,1,1)), 'rotation':R((0,120),(1.2,0))},
    'flames':{'scale':S((0,0,0),(.7,0,0),(1.2,1,.4))}, 'shards':{'scale':S((0,0,0),(1.2,0,0))}})
m.anim('idle', 1.0, True, {'star':{'scale':S((0,1,1),(.5,1.035,1),(1,1,1))}, 'runes':{'rotation':R((0,0),(.5,6),(1,0))},
    'flames':{'scale':S((0,1,.4),(.25,1,.55),(.5,1,.4),(.75,1,.55),(1,1,.4))}, 'shards':{'scale':S((0,0,0),(1,0,0))}})
m.anim('summoning', 2.0, False, {'star':{'scale':S((0,1,1),(.3,1.08,1),(.6,1,1),(.9,1.1,1),(1.2,1,1),(2,1.06,1))}, 'runes':{'rotation':R((0,0),(1,120),(2,360))},
    'flames':{'scale':S((0,1,.4),(.4,1,1.1),(.7,1,.8),(1,1,1.5),(1.3,1,1.1),(1.6,1,1.6),(2,1,1.2))},
    'shards':{'scale':S((0,0,0),(.4,1,1),(2,1,1)), 'position':[(0,[0,-5,0]),(2,[0,8,0])], 'rotation':R((0,0),(2,200))}})
m.anim('deactivation', 1.2, False, {'flames':{'scale':S((0,1,1.2),(.5,0,0))}, 'shards':{'scale':S((0,1,1),(.4,0,0))},
    'runes':{'scale':S((0,1,1),(.8,0,1)), 'rotation':R((0,0),(1.2,-120))}, 'star':{'scale':S((0,1.06,1),(.3,1.1,1),(1,0,1))},
    'circle':{'scale':S((0,1,1),(.5,1,1),(1.2,0,1)), 'rotation':R((0,0),(1.2,90))}})
for an in m.anims:
    for i in range(3):
        g = m.groups[f'frame{i}']
        kf = [dict(channel='scale', uuid=U(), time=round(n*.1,2), interpolation='step', data_points=[dict(x=int(n%3==i), y=int(n%3==i), z=int(n%3==i))]) for n in range(int(an['length']*10)+1)]
        an['animators'][g['uuid']] = dict(name=g['name'], type='bone', keyframes=kf)
m.save('unholy_portal', tex)

# ================= DIABRETE =================
SIZE, K = 512, 3          # atlas 512; 3 px de textura por unidade (cada face tem pintura propria)
tex = Image.new('RGBA', (SIZE,SIZE)); px = tex.load(); d = ImageDraw.Draw(tex)
MAT = dict(skin=(60,26,38), red=(134,24,38), belly=(104,32,40), horn=(44,33,38), bone=(88,22,34), claw=(206,188,164), mouth=(66,4,14))
shelf = [0,0,0]
def alloc(w, h):
    x, y, hh = shelf
    if x+w+1 > SIZE: x, y, hh = 0, y+hh+1, 0
    assert y+h <= SIZE, 'atlas cheio'
    shelf[:] = [x+w+1, y, max(hh,h)]; return x, y
def paint(mat, w, h, light, crack=False, rings=False):
    x0, y0 = alloc(w, h); c = MAT[mat]
    for y in range(h):
        for x in range(w):
            v = light*(1.14 - .3*y/max(1,h-1))                       # degrade de cima para baixo
            if min(w,h) > 3:
                if y == 0 or x == 0: v *= 1.18                        # quina iluminada
                elif y == h-1 or x == w-1: v *= .72                   # quina sombreada
            v *= random.choice((.93,1,1,1,1,1.07))
            if rings and y % 3 == 0: v *= .66
            if mat == 'skin' and (x+2*(y//3))%5 == 0 and y%3 == 0: v *= .74     # escamas
            if mat == 'belly' and y%3 == 2: v *= .7                   # placas do ventre
            px[x0+x, y0+y] = tuple(max(0,min(255,int(q*v))) for q in c)+(255,)
    if crack and w >= 5 and h >= 5:                                   # veio incandescente fino
        x, y = random.randint(1,w-2), 1; pts = [(x0+x,y0+y)]
        while y < h-2:
            y += random.randint(1,3); x = max(1,min(w-2,x+random.choice((-2,-1,1,2)))); pts.append((x0+x,y0+min(y,h-2)))
        d.line(pts, fill=(214,52,24,255)); d.point(pts[len(pts)//2], fill=(255,168,70,255))
    return [x0, y0, x0+w, y0+h]
def eye():
    x, y = alloc(8, 6); d.rectangle((x,y,x+7,y+5), fill=(214,16,20,255)); d.rectangle((x+1,y+1,x+6,y+4), fill=(255,62,30,255))
    d.rectangle((x+2,y+1,x+5,y+3), fill=(255,196,92,255)); d.rectangle((x+3,y+1,x+4,y+4), fill=(60,0,6,255)); d.point((x+2,y+1), fill=(255,255,235,255))
    return [x,y,x+8,y+6]
def box(g, name, a, b, mat, rot=None, piv=None, crack=False):
    dx, dy, dz = (max(1,round((b[i]-a[i])*K)) for i in range(3))
    if mat == 'eye':
        uv = eye(); f = {k:uv for k in 'north south east west up down'.split()}
    else:
        r = mat == 'horn'
        f = dict(north=paint(mat,dx,dy,1,crack,r), south=paint(mat,dx,dy,.84,False,r), east=paint(mat,dz,dy,.92,crack,r),
                 west=paint(mat,dz,dy,.92,crack,r), up=paint(mat,dx,dz,1.22), down=paint(mat,dx,dz,.64))
    m.cube(g, name, a, b, f, rot, piv)
def both(fn):
    for side, s in (('right',-1),('left',1)): fn(side, s, lambda a,b: (min(a*s,b*s), max(a*s,b*s)))
def bx(X, a, b, y0, y1, z0, z1): x0, x1 = X(a,b); return [x0,y0,z0], [x1,y1,z1]
def chain(g, name, pts, thick, mat):        # tubo curvo: cubos sobrepostos ao longo de uma linha
    n = 0
    for i in range(len(pts)-1):
        for j in range(2):
            t = (i + (j+.5)/2)/(len(pts)-1); w = thick[0] + (thick[1]-thick[0])*t
            A, B = pts[i], pts[i+1]
            a = [A[q]+(B[q]-A[q])*j/2 for q in range(3)]; b = [A[q]+(B[q]-A[q])*(j+1)/2 for q in range(3)]
            v = [b[q]-a[q] for q in range(3)]; L = math.sqrt(sum(q*q for q in v)); c = [(a[q]+b[q])/2 for q in range(3)]
            # cubo comprido em Y, inclinado ate seguir o segmento (primeiro X, depois Z)
            rx = math.degrees(math.asin(max(-1,min(1,v[2]/L)))); rz = math.degrees(math.atan2(-v[0], v[1]))
            box(g, f'{name}_{n}', [c[0]-w/2,c[1]-L/2-w*.2,c[2]-w/2], [c[0]+w/2,c[1]+L/2+w*.2,c[2]+w/2], mat, [rx,0,rz], c); n += 1

m = Model(SIZE)
m.group('imp', [0,0,0]); m.group('body', [0,5,0], 'imp')
box('body','hips',[-2.3,4,-1.4],[2.3,5.8,1.8],'skin')
box('body','belly',[-2,5.4,-1.9],[2,7.8,1.4],'belly', [-8,0,0])
box('body','waist',[-1.8,5.6,-.6],[1.8,8,2],'skin', [-12,0,0])
box('body','chest',[-2.8,7.4,-2.2],[2.8,10.4,1.6],'skin', [-14,0,0], crack=True)
box('body','upper_back',[-2.4,8,.6],[2.4,10.8,2.6],'skin', [-18,0,0], crack=True)
box('body','neck',[-1.8,9.8,-2],[1.8,11.4,1],'skin')
box('body','collar',[-2.4,10,-2.3],[2.4,10.7,-1.2],'bone', [-14,0,0])
box('body','glow_core',[-.6,8.2,-2.75],[.6,9.4,-2.3],'eye', [-14,0,45])
for i,y in enumerate((10.4,9,7.5,6.1)):
    box('body',f'spine_{i}',[-.5,y,2.1-i*.25],[.5,y+.9,3.3-i*.25],'horn',[35,0,0]); box('body',f'spine_tip_{i}',[-.25,y+.6,3-i*.25],[.25,y+1.2,3.9-i*.25],'horn',[48,0,0])
m.group('head', [0,10.5,-1], 'body')
box('head','skull',[-3.8,11,-4.4],[3.8,16.2,1.6],'skin')
box('head','skull_top',[-3,16,-3.8],[3,17,1],'skin'); box('head','skull_back',[-3,11.6,1.4],[3,15.4,2.4],'skin')
box('head','skull_wide',[-4.4,12,-3.4],[4.4,15.2,.8],'skin'); box('head','forehead',[-2.8,14.8,-4.8],[2.8,16.4,-4.2],'skin', crack=True)
box('head','chin_back',[-3,10.5,-2.6],[3,11.2,1],'skin')
box('head','snout',[-1.7,11.6,-6],[1.7,13.2,-4.3],'red'); box('head','snout_bridge',[-.9,12.8,-5.6],[.9,14.2,-4.3],'red', [18,0,0])
box('head','nose',[-1,12.7,-6.35],[1,13.4,-5.7],'horn')
for x in (-.75,.35): box('head','nostril',[x,12.85,-6.45],[x+.4,13.15,-6.3],'mouth')
box('head','mouth_in',[-2.4,10.7,-4.8],[2.4,11.7,-4.3],'mouth')
for i,x in enumerate((-1.6,-.9,-.2,.5,1.15)): box('head',f'tooth_up_{i}',[x,11.1 if i in (0,4) else 11.35,-5.95],[x+.45,11.7,-5.5],'claw')
m.group('jaw', [0,11.2,-2.2], 'head')
box('jaw','jaw_main',[-2.5,9.9,-5],[2.5,10.9,-2.2],'red'); box('jaw','jaw_front',[-1.6,9.8,-5.8],[1.6,10.8,-4.9],'red')
box('jaw','chin_spike',[-.4,8.9,-5.5],[.4,10,-4.8],'horn', [-18,0,0]); box('jaw','tongue',[-.8,10.8,-5],[.8,11.05,-3],'bone')
for i,x in enumerate((-1.45,-.7,.25,1)): box('jaw',f'fang_{i}',[x,10.7,-5.7],[x+.45,11.55 if i in (0,3) else 11.15,-5.25],'claw')
def face(side,s,X):
    box('head',f'socket_{side}',*bx(X,.8,3.8,13,15,-4.55,-4.35),'mouth', [0,0,14*s])
    box('head',f'glow_eye_{side}',*bx(X,1.2,3.3,13.35,14.6,-4.75,-4.5),'eye', [0,0,14*s])
    box('head',f'brow_{side}',*bx(X,.5,2.4,14.5,15.3,-5.2,-4.3),'horn', [0,0,16*s]); box('head',f'brow_out_{side}',*bx(X,2.2,4.2,14.9,15.6,-5,-4.2),'horn', [0,0,26*s])
    box('head',f'cheek_{side}',*bx(X,2.4,4.2,11.4,13,-4.7,-3),'skin'); box('head',f'cheek_spike_{side}',*bx(X,4,5.4,11.6,12.2,-3.2,-2.4),'horn', [0,0,-22*s])
    piv = [4.1*s,13.6,-.8]
    for i,(a,b,h,mat) in enumerate(((4,5.8,2.2,'skin'),(5.6,7.2,1.6,'bone'),(7,8.3,1,'bone'),(8.1,9.1,.5,'red'))):
        box('head',f'ear_{i}_{side}',*bx(X,a,b,13.6-h/2+i*.15,13.6+h/2+i*.15,-1.1,-.4),mat, [0,-20*s,20*s], piv)
    box('head',f'ear_in_{side}',*bx(X,4.4,7,13.2,14.2,-1.25,-1.05),'red', [0,-20*s,20*s], piv)
    m.group(f'horn_{side}', [2.3*s,16,-1.6], 'head')
    box(f'horn_{side}',f'horn_base_{side}',*bx(X,1.3,3.5,15.8,16.8,-2.9,-.6),'bone')
    chain(f'horn_{side}', f'curve_{side}', [(x*s,y,z) for x,y,z in ((2.4,16.2,-1.7),(3.5,17.8,-1.5),(4.4,19.2,-1),(4.6,20.6,-.5),(4.1,21.8,-.7),(3.2,22.6,-1.5))], (1.9,.45), 'horn')
both(face)
def limbs(side,s,X):
    a = f'{side}_arm'; m.group(a, [3*s,10,-.8], 'body')
    box(a,f'{side}_shoulder',*bx(X,2.4,4.6,9,10.8,-1.9,.4),'skin', crack=True)
    box(a,f'{side}_shoulder_spike',*bx(X,3.5,4.3,10.6,12,-1.1,-.3),'horn', [0,0,-30*s])
    box(a,f'{side}_upper',*bx(X,3,4.6,6.8,9.4,-1.6,0),'skin', [0,0,8*s], [3*s,10,-.8])
    f = f'{side}_forearm'; m.group(f, [4.2*s,7.2,-.8], a)
    box(f,f'{side}_elbow',*bx(X,3.5,5,6.4,7.6,-1.5,.2),'bone'); box(f,f'{side}_elbow_spike',*bx(X,4,4.5,6.6,7.2,0,1.3),'horn', [25,0,0])
    box(f,f'{side}_lower',*bx(X,3.5,5.3,4.4,6.8,-2,-.2),'skin', crack=True)
    box(f,f'{side}_wrist',*bx(X,3.4,5.4,4,4.8,-2.2,0),'bone')
    box(f,f'{side}_palm',*bx(X,3.5,5.3,2.8,4.1,-2.6,-.6),'red')
    for i,x in enumerate((3.5,4.15,4.8)):
        box(f,f'{side}_finger_{i}',*bx(X,x,x+.5,1.9,3,-2.9,-2.2),'red', [12,0,0]); box(f,f'{side}_claw_{i}',*bx(X,x+.08,x+.42,1,2.1,-3.2,-2.7),'claw', [28,0,0])
    box(f,f'{side}_thumb',*bx(X,3,3.6,2.4,3.4,-2.2,-1.6),'red', [0,0,-30*s]); box(f,f'{side}_thumb_claw',*bx(X,2.8,3.15,1.7,2.6,-2.3,-1.9),'claw', [20,0,-20*s])
    g = f'{side}_leg'; m.group(g, [1.7*s,5,0], 'imp')
    box(g,f'{side}_thigh',*bx(X,.8,3.2,3,5.6,-1.9,1.2),'skin', [18,0,0], crack=True)
    box(g,f'{side}_knee',*bx(X,1.2,2.8,2.7,4,-2.4,-1.2),'bone')
    box(g,f'{side}_shin',*bx(X,1.3,2.7,1.4,3.4,-.5,1.2),'skin', [-24,0,0]); box(g,f'{side}_heel',*bx(X,1.4,2.6,.6,2,.2,1.5),'bone')
    box(g,f'{side}_foot',*bx(X,1,3.2,0,1.1,-1.9,1.2),'red')
    for i,x in enumerate((.9,1.75,2.6)):
        box(g,f'{side}_toe_{i}',*bx(X,x,x+.65,0,.8,-2.8,-1.8),'red'); box(g,f'{side}_toe_claw_{i}',*bx(X,x+.12,x+.52,0,.45,-3.5,-2.7),'claw')
    w = f'{side}_wing'; piv = [1.5*s,9.8,2.4]; m.group(w, piv, 'body')
    el = [5.8*s, 12.6, 2.9]
    box(w,f'{w}_root',*bx(X,1.1,2.3,9.2,10.6,2,3.2),'skin')
    chain(w, f'{w}_arm', [piv, [3.6*s,11.7,2.9], el], (1.2,.8), 'bone')
    t = w+'_tip'; m.group(t, el, w); x0, y0 = abs(el[0]), el[1]
    box(t,f'{w}_knuckle',*bx(X,x0-.6,x0+.6,y0-.6,y0+.6,2.4,3.4),'bone')
    chain(t, f'{w}_thumb', [el, [(x0+.1)*s,y0+1.2,2.7], [(x0-.5)*s,y0+2,2.4]], (.6,.25), 'claw')
    ends = ((x0+6.6,y0-.4),(x0+4.4,y0-5.4),(x0+1.2,y0-7.4))
    for i,(ex,ey) in enumerate(ends): chain(t, f'{w}_rib{i}', [el, [(x0+ex)/2*s,(y0+ey)/2+.5,2.9], [ex*s,ey,2.9]], (.55,.22), 'bone')
    # membrana: desenhada para ligar exatamente as pontas dos "dedos"
    def web(g, nm, xa, xb, ya, yb, poly):
        W, H = round((xb-xa)*K), round((yb-ya)*K); u, v = alloc(W, H)
        P = [(u+(x-xa)*K, v+(yb-y)*K) for x,y in poly]
        mask = Image.new('L', tex.size); ImageDraw.Draw(mask).polygon(P, fill=255)
        for yy in range(v, v+H):
            for xx in range(u, u+W):
                if mask.getpixel((xx,yy)):
                    k = (1.2 - .6*(yy-v)/H) * random.choice((.9,1,1,1.08)); px[xx,yy] = (int(112*k), int(12*k), int(30*k), 255)
        d.line(P+P[:1], fill=(52,4,16,255))
        for p_ in P[1:]: d.line((P[0], ((P[0][0]+p_[0])/2+2, (P[0][1]+p_[1])/2+3), p_), fill=(78,6,22,255))
        f = [u,v,u+W,v+H]; mf = [u+W,v,u,v+H]
        xA, xB = X(xa,xb)
        m.cube(g, nm, [xA,ya,2.9], [xB,yb,2.9], dict(north=mf if s>0 else f, south=f if s>0 else mf))
    web(w, f'{w}_web_in', 1.4, x0, y0-8, y0+.2, [(x0,y0),(1.5,9.8),(1.5,6),(2.8,7),(3.4,y0-7.6),(x0-.9,y0-5.6),(ends[2][0],ends[2][1])])
    web(t, f'{w}_web_out', x0, x0+7, y0-8, y0+.2, [(x0,y0),ends[0],(x0+4.6,y0-3),ends[1],(x0+2.4,y0-5),ends[2],(x0,y0-6)])
both(limbs)
prev, z, y = 'body', 1.6, 5.2
for i,(n,ln,t,dy) in enumerate((('a',3,1.5,-1.2),('b',3,1.15,-.8),('c',3,.9,.4),('d',2.6,.65,1.4))):
    g = f'imp_tail_{n}'; m.group(g, [0,y,z], prev)
    chain(g, g+'_seg', [(0,y,z),(0,y+dy*.4,z+ln*.5),(0,y+dy,z+ln)], (t,t*.82), 'skin' if i%2 == 0 else 'bone')
    if i < 3: box(g,g+'_spike',[-.2,y+t*.3,z+1],[.2,y+t*.3+.8,z+1.6],'horn', [35,0,0])
    prev, z, y = g, z+ln, y+dy
u, v = alloc(16, 14)
d.polygon([(u,v+6),(u+5,v),(u+4,v+4),(u+15,v+7),(u+4,v+10),(u+5,v+13)], fill=(156,20,38,255), outline=(54,4,16,255))
m.cube(prev, 'tail_point', [0,y-2.2,z-.4], [0,y+2.2,z+4], dict(east=[u,v,u+16,v+14], west=[u+16,v,u,v+14]))

def r(*k): return {'rotation': [(t, list(v)) for t,*v in k]}
def p(*k): return {'position': [(t, list(v)) for t,*v in k]}
def sc(*k): return {'scale': [(t, [v,v,v]) for t,v in k]}
def cyc(T, amp, phase=0, axis=0, base=0, n=8):
    out = []
    for i in range(n+1):
        v = [0,0,0]; v[axis] = round(base + amp*math.sin(math.tau*i/n + phase), 2); out.append((round(T*i/n,3), *v))
    return out
def tail(T, ay, ax=0, base=0):
    return {f'imp_tail_{n}': {'rotation': [(t,[v[0],w[1],0]) for (t,*v),(_,*w) in zip(cyc(T,ax,-i*.8,0,base), cyc(T,ay,-i*.9,1))]} for i,n in enumerate('abcd')}
def wings(T, amp, base, fold, tipamp):
    o = {}
    for side,s in (('right',-1),('left',1)):
        o[f'{side}_wing'] = {'rotation': [(t,[0,fold*-s,v[2]]) for t,*v in cyc(T, amp*s, 0, 2, base*s)]}
        o[f'{side}_wing_tip'] = r(*cyc(T, tipamp*s, -1.1, 2))
    return o
m.anim('idle', 2.4, True, {'body': {**r(*cyc(2.4,1.5)), **p(*cyc(2.4,.25,0,1))}, 'head': r((0,0,0,0),(.6,2,10,3),(1.2,-2,0,0),(1.8,2,-10,-3),(2.4,0,0,0)),
    'jaw': r(*cyc(2.4,3,0,0,-3)), 'right_arm': r(*cyc(2.4,3,.6,0,8)), 'left_arm': r(*cyc(2.4,3,1.2,0,8)), **wings(2.4,7,0,22,5), **tail(2.4,16,4)})
for name,T,leg,bob,lean in (('walk',.8,32,.4,-3),('run',.5,55,.9,-18)):
    m.anim(name, T, True, {'right_leg': r(*cyc(T,leg)), 'left_leg': r(*cyc(T,leg,math.pi)), 'right_arm': r(*cyc(T,leg*.7,math.pi,0,8)), 'left_arm': r(*cyc(T,leg*.7,0,0,8)),
        'imp': p(*[(t,0,abs(v[1]),0) for t,*v in cyc(T,bob,0,1)]), 'body': r(*cyc(T,2,0,2,0)) if name=='walk' else r((0,lean,0,0),(T,lean,0,0)),
        'head': r((0,-lean*.7,0,0),(T,-lean*.7,0,0)), **wings(T,10 if name=='walk' else 18,0,25,8), **tail(T,18,6,-6 if name=='walk' else 8)})
m.anim('fly', .6, True, {**wings(.6,38,10,-8,22), 'imp': p(*cyc(.6,.8,math.pi,1,2)), 'body': r((0,-16,0,0),(.6,-16,0,0)), 'head': r((0,12,0,0),(.6,12,0,0)),
    'right_leg': r(*cyc(.6,6,0,0,-28)), 'left_leg': r(*cyc(.6,6,1,0,-20)), 'right_arm': r(*cyc(.6,6,0,0,25)), 'left_arm': r(*cyc(.6,6,1,0,25)), **tail(.6,8,9)})
m.anim('attack', .8, False, {'imp': p((0,0,0,0),(.2,0,-.8,1.5),(.4,0,2.5,-5),(.55,0,.5,-4),(.8,0,0,0)), 'body': r((0,0,0,0),(.2,8,0,0),(.4,-24,0,0),(.8,0,0,0)),
    'head': r((0,0,0,0),(.2,14,0,0),(.4,-10,0,0),(.52,6,0,0),(.8,0,0,0)), 'jaw': r((0,0,0,0),(.25,-38,0,0),(.4,-42,0,0),(.48,2,0,0),(.8,0,0,0)),
    'right_arm': r((0,8,0,0),(.2,140,0,-25),(.4,45,0,20),(.8,8,0,0)), 'left_arm': r((0,8,0,0),(.28,140,0,25),(.5,40,0,-20),(.8,8,0,0)),
    'right_forearm': r((0,0,0,0),(.2,35,0,0),(.4,0,0,0),(.8,0,0,0)), 'left_forearm': r((0,0,0,0),(.28,35,0,0),(.5,0,0,0),(.8,0,0,0)),
    **{k:r((0,0,0,0),(.2,0,0,25*s),(.45,0,0,-20*s),(.8,0,0,0)) for k,s in (('right_wing',-1),('left_wing',1))}, **tail(.8,12,10)})
m.anim('hurt', .5, False, {'imp': p((0,0,0,0),(.1,0,.5,1.8),(.5,0,0,0)), 'body': r((0,0,0,0),(.1,18,0,6),(.3,-4,0,-3),(.5,0,0,0)),
    'head': r((0,0,0,0),(.1,20,-12,8),(.5,0,0,0)), 'jaw': r((0,0,0,0),(.1,-28,0,0),(.5,0,0,0)),
    **{k:r((0,0,0,0),(.1,0,0,30*s),(.5,0,0,0)) for k,s in (('right_wing',-1),('left_wing',1))}})
m.anim('emerge', 2.0, False, {'imp': {**p((0,0,-24,0),(.5,0,-15,0),(1.0,0,-10,0),(1.6,0,1,0),(2,0,0,0))}, 'head': r((0,18,0,0),(.9,14,18,0),(1.2,6,-18,0),(2,0,0,0)),
    'jaw': r((0,0,0,0),(1.5,0,0,0),(1.7,-35,0,0),(2,0,0,0)), 'right_arm': r((0,160,0,0),(1.1,130,0,0),(1.8,8,0,0)), 'left_arm': r((0,160,0,0),(1.1,130,0,0),(1.8,8,0,0)),
    'right_wing': r((0,0,70,0),(1.4,0,60,0),(1.7,0,0,-30),(2,0,0,0)), 'left_wing': r((0,0,-70,0),(1.4,0,-60,0),(1.7,0,0,30),(2,0,0,0))})
m.anim('death', 1.0, False, {'imp': {**p((0,0,0,0),(1,0,9,0)), **r((0,0,0,0),(.4,0,20,0),(1,0,300,0)), **sc((0,1),(.35,1.08),(1,0))},
    'head': r((0,0,0,0),(.4,30,0,0),(1,35,0,0)), 'right_arm': r((0,0,0,0),(.4,40,0,-60),(1,60,0,-80)), 'left_arm': r((0,0,0,0),(.4,40,0,60),(1,60,0,80))})
m.save('unholy_summon', tex)
print(len(m.el), 'cubos')
