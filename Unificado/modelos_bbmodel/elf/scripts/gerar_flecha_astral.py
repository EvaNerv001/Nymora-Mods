"""Gera astral_arrow.bbmodel + texturas. Ponta em -Z (norte), pivô no centro da flecha."""
import json, uuid, base64, io, math, random
from pathlib import Path
from PIL import Image
OUT = Path(__file__).resolve().parent.parent
random.seed(7)
# paleta: cada material é um bloco 16x16 da textura 64x32
MATS = {'wood':(112,78,48),'vine':(70,160,80),'gold':(228,192,90),'silver':(200,238,222),
        'emerald':(30,205,125),'glow':(165,255,205),'leaf':(36,155,100),'dark':(20,90,70)}
GLOW = set(MATS)
tex = Image.new('RGBA',(64,32)); emi = Image.new('RGBA',(64,32))
UV = {}
for i,(n,c) in enumerate(MATS.items()):
    ox,oy = i%4*16, i//4*16; UV[n]=(ox,oy)
    for x in range(16):
        for y in range(16):
            k = 0.98 - y*0.016 + random.uniform(-.08,.08)
            if n in ('wood','vine') and x%5==0: k*=.75
            if n in ('leaf','silver') and (x+y)%7==0: k*=1.2
            p = tuple(min(255,int(v*k)) for v in c)+(255,)
            tex.putpixel((ox+x,oy+y),p)
            if n in GLOW: emi.putpixel((ox+x,oy+y),p)
els=[]; groups={}
uid=lambda:str(uuid.UUID(int=random.getrandbits(128),version=4))
def cube(g,mat,x,y,z,w,h,d,rz=0,rx=0,ry=0,pivot=None):
    """centro (x,y,z) e tamanho (w,h,d)"""
    ox,oy=UV[mat]; f=[round(x-w/2,3),round(y-h/2,3),round(z-d/2,3)]; t=[round(x+w/2,3),round(y+h/2,3),round(z+d/2,3)]
    dims={'north':(w,h),'south':(w,h),'east':(d,h),'west':(d,h),'up':(w,d),'down':(w,d)}
    e={'name':f'{g}_{mat}','type':'cube','uuid':uid(),'from':f,'to':t,'box_uv':False,'autouv':0,
       'origin':pivot or [x,y,z],'rotation':[rx,ry,rz],
       'faces':{k:{'uv':[ox,oy,ox+max(1,min(16,a)),oy+max(1,min(16,b))],'texture':0} for k,(a,b) in dims.items()}}
    els.append(e); groups.setdefault(g,[]).append(e['uuid'])
def radial(g,mat,ang,r,z,w,h,d):
    """cubo a distância r do eixo, girado ang graus em Z"""
    a=math.radians(ang); x,y=-math.sin(a)*r, math.cos(a)*r
    cube(g,mat,round(x,3),round(y,3),z,w,h,d,rz=ang)
# haste: núcleo octogonal de madeira
for a in (0,45): cube('shaft','wood',0,0,1,.8,.8,20,rz=a)
# cipó em dupla hélice com folhinhas
for i in range(22):
    for s in (0,180): radial('shaft','vine',i*30+s,.6,-7+i*.75,.55,.3,.6)
for i,z in enumerate((-5,0,5)):
    radial('shaft','leaf',60+i*120,1.15,z,.7,1,.35); radial('shaft','leaf',60+i*120,1.75,z+.35,.35,.45,.3)
# runas luminosas
for z,n in ((-3.5,3),(-1.5,2),(2,3),(4,2),(7,3)):
    for a in (45,135,225,315): radial('runes','glow',a,.55,z,.18,.18,.35*n)
# anéis dourados
for z,s in ((-8.5,1.7),(-7.7,1.25),(9,1.35),(11,1.25)):
    for a in (0,45): cube('shaft','gold',0,0,z,s,s,.45,rz=a)
# ponta: cristal facetado que afina, mais lâminas curvas
for z,s in ((-9.4,1.5),(-10.4,1.9),(-11.4,1.5),(-12.4,1.1),(-13.3,.75),(-14.1,.45),(-14.8,.2)):
    cube('head','emerald',0,0,z,s,s,1,rz=45)
for a in (0,90,180,270):
    radial('head','glow',a,.25+.55,-10.4,.2,.5,2.4)
for a in (90,270):   # lâminas principais (crescente voltado para trás)
    for r,z,d in ((1.35,-11,2.4),(1.9,-10,2),(2.35,-9,1.6),(2.65,-8.1,1)):
        radial('head','silver',a,r,z,.28,.7,d)
    radial('head','gold',a,1.2,-9.2,.4,1,.7)
for a in (0,180): radial('head','silver',a,1.2,-10.2,.24,.7,1.8); radial('head','silver',a,1.6,-9.3,.22,.45,1)
# penas em forma de folha
for a in (0,90,180,270):
    for z,h,d in ((6,.7,1),(7,1.4,1),(8,2,1),(9,2.3,1),(10,1.9,1),(11,1.1,1),(12,.5,1)):
        radial('fletching','leaf',a,.4+h/2,z,.18,h,d)
        radial('fletching','dark' if z<8 else 'emerald',a,.4+h+.12,z+.15,.24,.25,.75)
    for i in range(5): radial('fletching','glow',a,.75+i*.28,7+i*.95,.26,.2,1)
# culatra de cristal
for z,s in ((11.7,.9),(12.4,1.2),(13.1,.7),(13.6,.3)): cube('nock','emerald',0,0,z,s,s,.7,rz=45)
gid={g:uid() for g in ['astral_arrow',*groups]}
def grp(n,o): return {'name':n,'uuid':gid[n],'origin':o,'rotation':[0,0,0],'export':True,'visibility':True}
origins={'head':[0,0,-9],'fletching':[0,0,9],'nock':[0,0,12]}
def anim(name,length,tracks):
    an={}
    for g,ch,keys in tracks:
        a=an.setdefault(gid[g],{'name':g,'type':'bone','keyframes':[]})
        for t,v in keys: a['keyframes'].append({'channel':ch,'time':t,'uuid':uid(),'interpolation':'linear','data_points':[dict(zip('xyz',v))]})
    return {'uuid':uid(),'name':name,'loop':'loop','length':length,'snapping':24,'animators':an}
def b64(im):
    b=io.BytesIO(); im.save(b,'PNG'); return 'data:image/png;base64,'+base64.b64encode(b.getvalue()).decode()
tex.save(OUT/'astral_arrow.png'); emi.save(OUT/'astral_arrow_glow.png')
model={'meta':{'format_version':'5.0','model_format':'free','box_uv':False},'name':'astral_arrow','model_identifier':'astral_arrow',
 'resolution':{'width':64,'height':32},'elements':els,
 'groups':[grp(n,origins.get(n,[0,0,0])) for n in gid],
 'outliner':[{'uuid':gid['astral_arrow'],'isOpen':True,'children':[{'uuid':gid[g],'children':c} for g,c in groups.items()]}],
 'textures':[{'name':'astral_arrow.png','id':'0','uuid':uid(),'width':64,'height':32,'uv_width':64,'uv_height':32,'source':b64(tex)}],
 'animations':[
  anim('idle',3,[('astral_arrow','position',[(0,(0,0,0)),(.75,(0,.4,0)),(1.5,(0,0,0)),(2.25,(0,-.4,0)),(3,(0,0,0))])]),
  anim('flight',.5,[('astral_arrow','rotation',[(0,(0,0,0)),(.5,(0,0,360))])])]}
(OUT/'astral_arrow.bbmodel').write_text(json.dumps(model))
print(len(els),'cubos')
