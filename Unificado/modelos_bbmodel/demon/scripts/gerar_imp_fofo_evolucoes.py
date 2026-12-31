"""Niveis 2 e 3 do Cute Imp: partem do unholy_summon_cute.bbmodel (mesmos ossos, pivos e animacoes) e so ADICIONAM pecas."""
import json, uuid, random, io, base64, pathlib
from PIL import Image, ImageDraw
D = pathlib.Path(__file__).resolve().parent.parent
U = lambda: str(uuid.uuid4())
MAT = dict(robe=(104,16,36), shade=(70,8,28), gold=(244,190,56), gold2=(196,132,30), horn=(76,46,60), fur=(240,232,224), gem=(255,40,60),
           velvet=(168,22,36), wood=(74,36,28), f1=(214,40,16), f2=(255,134,24), f3=(255,226,110))

class Evo:
    def __init__(s):
        random.seed(5)
        s.j = json.load(open(D/'unholy_summon_cute.bbmodel'))
        old = Image.open(io.BytesIO(base64.b64decode(s.j['textures'][0]['source'].split(',')[1]))).convert('RGBA')
        s.tex = Image.new('RGBA', (1024,1024)); s.tex.paste(old, (0,0)); s.d = ImageDraw.Draw(s.tex)
        s.shelf = [old.width+2, 0, 0]
        s.G = {}
        def idx(n):
            if isinstance(n, dict):
                s.G[n['name']] = n
                for c in n['children']: idx(c)
        for n in s.j['outliner']: idx(n)
        s.E = {e['uuid']: e for e in s.j['elements']}
    def paint(s, mat, w, h, light):
        x, y, hh = s.shelf
        if x+w+1 > 1024: x, y, hh = 514, y+hh+1, 0
        assert y+h < 1024
        s.shelf = [x+w+1, y, max(hh,h)]
        for j in range(0,h,2):
            for i in range(0,w,2):
                v = light*random.choice((.88,.95,1,1,1.08)); c = MAT[mat]
                if mat == 'fur' and random.random() < .1: c, v = (46,22,30), 1
                s.d.rectangle((x+i, y+j, x+min(w,i+2)-1, y+min(h,j+2)-1), fill=tuple(min(255,int(q*v)) for q in c)+(255,))
        return [x, y, x+w, y+h]
    def group(s, name, pivot, parent):
        g = dict(name=name, uuid=U(), origin=pivot, rotation=[0,0,0], children=[], isOpen=False)
        s.G[parent]['children'].append(g); s.G[name] = g
    def box(s, g, name, x0,x1, y0,y1, z0,z1, mat, rot=None, piv=None):
        w,h,z = (max(2,round(v*2)) for v in (x1-x0,y1-y0,z1-z0))
        uv = dict(north=s.paint(mat,w,h,1), south=s.paint(mat,w,h,.82), east=s.paint(mat,z,h,.9), west=s.paint(mat,z,h,.9), up=s.paint(mat,w,z,1.18), down=s.paint(mat,w,z,.65))
        e = dict(name=name, uuid=U(), type='cube', box_uv=False, origin=piv or [(x0+x1)/2,(y0+y1)/2,(z0+z1)/2], rotation=rot or [0,0,0],
                 faces={k: {'uv': v, 'texture': 0} for k, v in uv.items()})
        e['from'], e['to'] = [x0,y0,z0], [x1,y1,z1]
        s.j['elements'].append(e); s.E[e['uuid']] = e; s.G[g]['children'].append(e['uuid'])
    def flame(s, parent, name, x, y, z, k=1.0):
        s.group(name, [x, y+2*k, z], parent)
        layers = dict(a=((1.7,0,2.2,'f1'),(1.3,1.8,3.8,'f1'),(.7,3.6,5.2,'f1')), b=((1.2,.3,2.6,'f2'),(.7,2.4,4.2,'f2')), c=((.6,.6,2.2,'f3'),))
        for t, boxes in layers.items():
            s.group(f'{name}_{t}', [x, y+.4*k, z], name)
            for i,(w,y0,y1,m) in enumerate(boxes):
                d = w*k if m == 'f1' else 1.7*k + (.12 if m == 'f2' else .24)
                s.box(f'{name}_{t}', f'glow_{name}_{t}{i}', x-w*k, x+w*k, y+y0*k, y+y1*k, z-d, z+d, m)
        for i in range(6):
            px, py = x + (i%3-1)*1.3*k, y+2*k
            s.group(f'{name}_spark{i}', [px, py, z], name)
            s.box(f'{name}_spark{i}', f'glow_{name}_spark{i}', px-.35, px+.35, py-.35, py+.35, z-.35, z+.35, 'f3' if i%2 else 'f2')
    def cape(s, cloth, hem, trim):
        """3 colunas x 3 gomos encadeados; a do meio e curta para a cauda passar."""
        for col, x0, x1, n in (('l',-6.8,-2.2,3), ('m',-2.2,2.2,1), ('r',2.2,6.8,3)):
            parent, y = 'body', 11.8
            for k in range(n):
                g = f'cape_{col}_{k}'; h = 3.3; flare = k*.35
                a, b = x0 - (flare if col == 'l' else 0), x1 + (flare if col == 'r' else 0)
                s.group(g, [(x0+x1)/2, y, 6.2], parent)
                z = 6 + k*.25
                s.box(g, g+'_cloth', a, b, y-h-.2, y, z, z+.7, cloth)
                s.box(g, g+'_lining', a+.2, b-.2, y-h, y-.2, z-.25, z, 'shade')
                s.box(g, g+'_fold', (a+b)/2-.45, (a+b)/2+.45, y-h, y-.1, z+.7, z+1.05, cloth)
                if col != 'm': s.box(g, g+'_edge', a-.2 if col == 'l' else b-.5, a+.5 if col == 'l' else b+.2, y-h-.2, y, z-.1, z+.85, trim)
                if k == n-1:
                    s.box(g, g+'_hem', a-.1, b+.1, y-h-1, y-h-.1, z-.1, z+.85, hem)
                    for i,t in enumerate((a+.3, (a+b)/2-.6, b-1.5)): s.box(g, f'{g}_point{i}', t, t+1.2, y-h-(2 if i == 1 else 1.5), y-h-.9, z, z+.7, trim)
                parent, y = g, y-h
    def horns(s):                       # chifres maiores, escuros e com anel dourado
        for side in ('right','left'):
            g = s.G[f'horn_{side}']; o = g['origin']
            ids = [c for c in g['children'] if isinstance(c,str)]
            for c in ids:
                e = s.E[c]
                for k in ('from','to','origin'): e[k] = [round(o[i]+(e[k][i]-o[i])*1.14,3) for i in range(3)]
                for f in e['faces'].values():
                    u = f['uv']; w, h = int(abs(u[2]-u[0])) or 2, int(abs(u[3]-u[1])) or 2
                    f['uv'] = s.paint('horn', w, h, 1.25 if ids.index(c) % 2 else .95)
            for n, mat in ((3,'gold'), (4,'gold2')):
                e = s.E[ids[n]]; a, b = e['from'], e['to']
                s.box(f'horn_{side}', f'horn_ring_{side}_{n}', a[0]-.25,b[0]+.25, a[1]+.2,a[1]+.9, a[2]-.25,b[2]+.25, mat)
    def mirror(s, a, b, sg): return (min(a*sg,b*sg), max(a*sg,b*sg))
    def own_bone(s, name, pivot, parent, prefix):      # junta cubos ja criados num osso proprio
        s.group(name, pivot, parent)
        ids = [c for c in s.G[parent]['children'] if isinstance(c,str) and s.E[c]['name'].startswith(prefix)]
        s.G[parent]['children'] = [c for c in s.G[parent]['children'] if not (isinstance(c,str) and c in ids)]
        s.G[name]['children'] = ids
    def save(s, name):
        buf = io.BytesIO(); s.tex.save(buf,'PNG'); s.tex.save(D/f'{name}.png')
        t = s.j['textures'][0]; t.update(name=name+'.png', uv_width=1024, uv_height=1024, width=1024, height=1024, source='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode())
        s.j['resolution'] = dict(width=1024, height=1024); s.j['name'] = name
        json.dump(s.j, open(D/f'{name}.bbmodel','w'), separators=(',',':'))
        print(name, len(s.j['elements']), 'cubos')

# ===================== NIVEL 2: capuz e manto, chama na mao =====================
m = Evo(); m.horns(); B = m.box
# capuz: topo, laterais, nuca; a frente fica aberta (olhos e rosto livres)
B('head','hood_top',-8.6,8.6,21.6,23,-6.6,4.4,'robe'); B('head','hood_crown',-6,6,23,23.8,-4,3,'shade')
B('head','hood_back',-8.6,8.6,12,21.8,3.6,5.4,'robe'); B('head','hood_point',-3,3,14,21,5.4,6.8,'shade')
for sg in (-1,1):
    X = lambda a,b: m.mirror(a,b,sg)
    B('head',f'hood_side_{sg}',*X(7.9,9.4),12.4,22,-6.6,4.4,'robe')
    B('head',f'hood_rim_side_{sg}',*X(7.6,9.5),12,21.4,-7.8,-6.6,'gold')
    B('head',f'hood_rim_corner_{sg}',*X(6,8.8),20.6,22.6,-7.9,-6.6,'gold')
    B('head',f'hood_drape_{sg}',*X(6.4,9),10.4,12.6,-6.8,-4,'robe'); B('head',f'hood_drape_trim_{sg}',*X(6.3,9.1),9.8,10.5,-6.9,-3.9,'gold')
B('head','hood_rim_top',-6.2,6.2,21.7,23,-8,-6.6,'gold')
# ombreira, fecho e manto aberto no meio (a cauda passa)
B('body','capelet',-5.8,5.8,9.6,11.8,-4.2,6,'robe'); B('body','capelet_trim',-5.9,5.9,9,9.7,-4.35,-3.4,'gold')
B('body','clasp',-1,1,9.4,11.2,-4.9,-4.2,'gold'); B('body','glow_clasp_gem',-.45,.45,9.85,10.75,-5.05,-4.85,'gem')
m.cape('robe','gold','gold')
B('cape_m_0','emblem',-1.2,1.2,9,10.8,6.9,7.3,'gold'); B('cape_m_0','glow_emblem_gem',-.5,.5,9.4,10.4,7.2,7.5,'gem')
for sg in (-1,1): B('body',f'cape_side_{sg}',*m.mirror(4.6,6,sg),4,10,0,6,'shade')
for side, sg in (('right',-1),('left',1)):
    X = lambda a,b: m.mirror(a,b,sg)
    B(f'{side}_forearm',f'sleeve_{side}',*X(2.1,6.5),3.2,6.4,-5.4,-1.4,'robe'); B(f'{side}_forearm',f'cuff_{side}',*X(1.9,6.7),2.9,3.7,-5.6,-1.2,'gold')
m.flame('imp', 'wisp', -13, 9, -4, 1.15)
m.own_bone('hood', [0,22,3], 'head', 'hood_')
m.save('unholy_summon_cute_2')

# ===================== NIVEL 3: coroa, capa real, cetro e almofada =====================
m = Evo(); m.horns(); B = m.box
B('head','crown_base',-3.8,3.8,22.2,24,-6,.6,'gold'); B('head','crown_band',-4,4,22.2,22.8,-6.2,.8,'gold2')
for i,(x,h) in enumerate(((-3.8,2.4),(-1.9,1.5),(-.7,3.2),(1.1,1.5),(2.6,2.4))):
    for z in (-6,-.6):
        B('head',f'crown_tip_{i}',x,x+1.2,24,24+h,z,z+1.2,'gold'); B('head',f'crown_pearl_{i}',x+.2,x+1,24+h,24+h+.7,z+.2,z+1,'f3')
B('head','glow_crown_gem',-.7,.7,22.6,23.8,-6.45,-6,'gem')
B('body','fur_collar',-6.2,6.2,9.4,11.8,-4.4,6.4,'fur'); B('body','brooch',-1,1,9.2,11,-5,-4.4,'gold'); B('body','glow_brooch_gem',-.45,.45,9.65,10.55,-5.15,-4.95,'gem')
m.cape('velvet','fur','fur')
for sg in (-1,1):
    X = lambda a,b: m.mirror(a,b,sg)
    B('body',f'royal_side_{sg}',*X(4.8,6.6),3,10,0,6.2,'velvet'); B('body',f'lapel_{sg}',*X(3.4,5.4),4,9.6,-4.3,-3,'fur')
# cetro solto no ar, ao lado (osso proprio, longe da mao)
m.group('staff', [-13,9,-5], 'imp')
B('staff','staff_shaft',-13.6,-12.4,1,17,-5.6,-4.4,'wood')
for i,(y,w) in enumerate(((1,.9),(11,.9),(16.4,1.5),(17.4,1.1))): B('staff',f'staff_ring_{i}',-13-w,-13+w,y,y+.9,-5-w,-5+w,'gold')
for dx in (-1.5,1.5): B('staff','staff_claw',-13+dx-.35,-13+dx+.35,18,20,-5.35,-4.65,'gold')
m.flame('staff', 'staff_fire', -13, 18.4, -5, .95)
# sobe o diabrete e coloca a almofada embaixo (relativa ao osso "imp": nasce, flutua e some junto)
UP = 7.2
for e in m.j['elements']:
    for k in ('from','to','origin'): e[k] = [e[k][0], e[k][1]+UP, e[k][2]]
for n, g in m.G.items():
    if n != 'imp': g['origin'] = [g['origin'][0], g['origin'][1]+UP, g['origin'][2]]
m.group('cushion', [0,0,0], 'imp')
# travesseiro bem cheio: barriga larga no meio, bordas arredondadas
for i,(inx,y0,y1,mat) in enumerate(((3.6,0,.8,'shade'),(1.9,.8,1.7,'shade'),(.6,1.7,2.8,'velvet'),(0,2.8,4.6,'velvet'),(.6,4.6,5.6,'velvet'),(1.7,5.6,6.4,'velvet'),(3.1,6.4,7,'velvet'),(5,7,7.3,'velvet'))):
    B('cushion',f'puff_x{i}',-12.8+inx,12.8-inx,y0,y1,-10+inx*.9,9-inx*.9,mat); B('cushion',f'puff_z{i}',-11+inx,11-inx,y0,y1,-12+inx,11-inx,mat)
for z in (-12.3,10.7): B('cushion','trim_fb',-11.2,11.2,3.2,4.2,z,z+1.6,'gold')
for x in (-13.1,11.5): B('cushion','trim_lr',x,x+1.6,3.2,4.2,-10.2,9.2,'gold')
# 4 alcas das pontas, cada uma com 2 gomos (fisica)
for n,(x,z) in enumerate(((-12,-11),(12,-11),(-12,10),(12,10))):
    B('cushion',f'tassel_knot_{n}',x-1.1,x+1.1,2.7,4.7,z-1.1,z+1.1,'gold')
    m.group(f'tassel_{n}', [x,3,z], 'cushion'); m.group(f'tassel_{n}_end', [x,.4,z], f'tassel_{n}')
    B(f'tassel_{n}',f'cord_{n}',x-.4,x+.4,.4,3,z-.4,z+.4,'gold2')
    B(f'tassel_{n}_end',f'bulb_{n}',x-1,x+1,-.8,.5,z-1,z+1,'gold'); B(f'tassel_{n}_end',f'fringe_{n}',x-.8,x+.8,-2.8,-.8,z-.8,z+.8,'gold2')
# na almofada ele flutua: andar/correr nao mexem pernas nem bracos
legs = {m.G[n]['uuid'] for n in ('right_leg','left_leg','right_arm','left_arm','right_forearm','left_forearm')}
for a in m.j['animations']:
    if a['name'] in ('walk','run','shuffle','hop'): a['animators'] = {k: v for k, v in a['animators'].items() if k not in legs}
m.own_bone('crown', [0,22.2+UP,-2.7], 'head', ('crown_','glow_crown'))
m.save('unholy_summon_cute_3')
