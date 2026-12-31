#!/usr/bin/env python3
"""Original Nymora voxel bartender. Creates editable .bbmodel and in-game animation atlas.
All art is generated from original cuboids; no external textures or dependencies beyond NumPy and Pillow.
"""
import math,json,uuid
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'src/main/resources/assets/nymora_events/textures/gui/tavern'
OUT.mkdir(parents=True,exist_ok=True)
# coordinates Minecraft-style: X horizontal, Y up, Z toward camera.
P={
 'skin':'#9d425c','skinLight':'#b95972','skinDark':'#642940','hair':'#291b36','hairHi':'#49304f',
 'horn':'#4b334a','hornHi':'#866261','eye':'#f7cb72','pupil':'#471c31','white':'#fce7ac',
 'dress':'#39233f','cloth':'#68405e','trim':'#a97552','gold':'#dda85b','apron':'#281d32',
 'boot':'#261d35','tail':'#7a304b','cup':'#d4a85d','liquid':'#a46dd2','lip':'#54203e',
 'blush':'#d66a7d','black':'#211521'
}
boxes=[]
def box(name,c,s,mat,group='body'):
 boxes.append(dict(name=name,c=list(c),s=list(s),mat=mat,group=group))
# Body, outfit and legs.
box('boot_L',(-1.75,2.0,0.05),(3,4,3.5),'boot','body')
box('boot_R',(1.75,2.0,0.05),(3,4,3.5),'boot','body')
box('boot_trim_L',(-1.75,3.6,1.8),(3,.6,.4),'trim')
box('boot_trim_R',(1.75,3.6,1.8),(3,.6,.4),'trim')
box('skirt',(0,5.8,0),(7.4,4.3,5),'dress')
box('hem',(0,4.0,0),(7.65,.65,5.2),'cloth')
box('torso',(0,9.0,0),(6.0,5.3,4.2),'cloth')
box('apron',(0,6.7,2.28),(4.8,4.8,.4),'apron')
box('apron_trim',(0,4.5,2.55),(4.9,.40,.25),'gold')
box('belt',(0,8.1,0),(6.5,.9,4.5),'trim')
box('buckle',(0,8.12,2.56),(1.65,1.2,.4),'gold')
box('buckle_inside',(0,8.12,2.79),(.65,.55,.15),'black')
box('vest_L',(-1.9,9.8,2.19),(1.5,3,.55),'dress')
box('vest_R',(1.9,9.8,2.19),(1.5,3,.55),'dress')
box('collar',(0,11.0,2.26),(3.2,.75,.55),'trim')
box('pendant',(0,10.25,2.65),(.9,.9,.38),'liquid')
box('neck',(0,12.0,0),(2.7,1.4,2.6),'skin')
# Head and hair silhouette; face looks forward.
box('head',(0,15.5,0),(7.4,7.0,6.5),'skin','head')
box('cheek_L',(-3.45,14.1,2.8),(.66,1.3,.65),'skinLight','head')
box('cheek_R',(3.45,14.1,2.8),(.66,1.3,.65),'skinLight','head')
box('hair_back',(0,15.5,-2.55),(8.3,7.7,2.35),'hair','head')
box('hair_top',(0,19.0,0),(8.7,1.85,7.0),'hair','head')
box('fringe_L',(-2.6,17.9,3.25),(3.1,2.4,.95),'hair','head')
box('fringe_center',(-.3,18.4,3.26),(2.8,1.5,1.0),'hairHi','head')
box('fringe_R',(2.75,18.4,3.25),(2.4,1.6,.95),'hair','head')
box('hair_lock_L',(-3.85,15.9,1.0),(1.2,5.8,3.45),'hair','head')
box('hair_lock_R',(3.90,14.85,.8),(1.3,7.3,3.6),'hair','head')
box('hair_streak',(3.82,15.5,2.8),(.58,4,.52),'hairHi','head')
box('ear_L',(-4.15,15.1,.0),(1.7,1.25,1.5),'skinDark','head')
box('ear_R',(4.15,15.1,.0),(1.7,1.25,1.5),'skinDark','head')
box('earring',(4.5,14.4,.75),(.55,1.3,.5),'gold','head')
# Eyes, brow and expression are separate geometry (blink during animation).
for s,tag in [(-1,'L'),(1,'R')]:
 x=s*1.92
 box('eye_'+tag,(x,15.95,3.31),(2.12,1.6,.18),'black','eyes')
 box('iris_'+tag,(x+.08,15.88,3.45),(1.37,1.08,.14),'eye','eyes')
 box('pupil_'+tag,(x+.28,15.83,3.55),(.45,.92,.09),'pupil','eyes')
 box('glint_'+tag,(x-.37,16.16,3.60),(.28,.28,.09),'white','eyes')
 box('brow_'+tag,(x,17.0,3.35),(2.15,.34,.25),'hair','head')
 box('blush_'+tag,(s*2.57,14.70,3.35),(1.0,.35,.12),'blush','head')
box('nose',(0,15.08,3.42),(.85,.65,.5),'skinLight','head')
box('smile',(0,13.98,3.34),(1.5,.34,.16),'lip','mouth')
box('fang_L',(-.60,14.0,3.46),(.27,.43,.12),'white','mouth')
box('fang_R',(.60,14.0,3.46),(.27,.43,.12),'white','mouth')
# Segmented horn shape, tapered upward and outward.
for s,tag in [(-1,'L'),(1,'R')]:
 for j,(x,y,z,w,h,d) in enumerate([(3.15,19.3,-.75,1.8,1.9,2.0),(3.8,20.6,-.80,1.55,1.65,1.7),(4.15,21.8,-.75,1.12,1.4,1.4),(4.05,22.65,-.62,.65,.9,.8)]):
  box('horn_'+tag+str(j),(s*x,y,z),(w,h,d),'hornHi' if j==1 else 'horn','head')
# Sleeves and hands, attached to independent shoulder bones.
for s,tag in [(-1,'L'),(1,'R')]:
 g='arm_'+tag
 box('shoulder_'+tag,(s*4.1,10.5,0),(2.55,2.8,3.2),'dress',g)
 box('sleeve_'+tag,(s*4.4,8.4,.15),(2.1,2.6,2.7),'cloth',g)
 box('cuff_'+tag,(s*4.4,7.4,.25),(2.22,.6,2.8),'gold',g)
 box('hand_'+tag,(s*4.4,6.5,.35),(1.8,1.8,2.25),'skin',g)
# The left hand holds a fantastical chalice.
box('chalice_stem',(-4.4,6.35,2.2),(.5,1.5,.5),'cup','arm_L')
box('chalice_foot',(-4.4,5.7,2.2),(1.5,.45,1.5),'cup','arm_L')
box('chalice_bowl',(-4.4,7.55,2.2),(1.9,1.4,1.9),'cup','arm_L')
box('chalice_rim',(-4.4,8.25,2.2),(2.15,.32,2.15),'gold','arm_L')
box('chalice_liquid',(-4.4,8.42,2.2),(1.5,.12,1.5),'liquid','arm_L')
# Tail behind the silhouette.
for j,(x,y,z,w,h,d) in enumerate([(2.8,5.8,-2.5,1.1,1.1,2.0),(4.0,5.1,-3.35,1.7,1.0,1.0),(5.4,5.5,-3.6,1.4,1.0,1.0),(6.2,6.45,-3.6,1.0,1.65,1.0),(6.35,7.55,-3.6,.75,1.15,.8),(6.3,8.5,-3.6,1.7,1.0,.9),(6.3,9.05,-3.6,.85,.75,.7)]):
 box('tail_'+str(j),(x,y,z),(w,h,d),'tail','tail')
# Animation is driven by bone rotations, exported to editable model plus atlas.
NAMES=['idle','think','sip','offer','win','lose','card']
PIV={'body':(0,0,0),'head':(0,12,0),'eyes':(0,12,0),'mouth':(0,12,0),
     'arm_L':(-3.5,11.7,0),'arm_R':(3.5,11.7,0),'tail':(2.5,6,-2)}
def rot(x=0,y=0,z=0):
 x,y,z=map(math.radians,(x,y,z))
 RX=np.array([[1,0,0],[0,math.cos(x),-math.sin(x)],[0,math.sin(x),math.cos(x)]])
 RY=np.array([[math.cos(y),0,math.sin(y)],[0,1,0],[-math.sin(y),0,math.cos(y)]])
 RZ=np.array([[math.cos(z),-math.sin(z),0],[math.sin(z),math.cos(z),0],[0,0,1]])
 return RZ@RY@RX
def pose(name,t):
 s=math.sin(t*2*math.pi); pulse=math.sin(math.pi*t)**2
 a={'head':(1.5*s,3*s,1.5*s),'arm_L':(-8+2*s,0,-6),'arm_R':(2*s,0,6),'tail':(0,7*s,4*s)}
 if name=='think':
  a.update(head=(7,6+5*s,-8),arm_R=(-45,0,24),arm_L=(-12,0,-8))
 elif name=='sip':
  a.update(head=(-14*pulse,0,4*pulse),arm_L=(-79*pulse-8,3*pulse,-22*pulse-6))
 elif name=='offer':
  a.update(head=(4*pulse,-4,4*pulse),arm_L=(-56*pulse-8,0,3),arm_R=(-18*pulse,0,12))
 elif name=='win':
  a.update(head=(-7,5*s,-7*s),arm_L=(-65-12*s,0,-32),arm_R=(-45+10*s,0,35),tail=(0,12*s,10*s))
 elif name=='lose':
  a.update(head=(13,1.5*s,-8),arm_L=(3,0,-7),arm_R=(8,0,8),tail=(0,3*s,-10))
 elif name=='card':
  a.update(head=(4,-4,9*pulse),arm_R=(-52*pulse-10,2,25*pulse+6),arm_L=(-12,0,-10))
 return a

# 128px pixels, orthographic perspective, per-face normals and z-buffer.
W=H=128; scale=4.5
# front 3/4 view with a subtle downward gaze
cam=np.array([.23,.105,1.]); cam/=np.linalg.norm(cam)
right=np.cross(np.array([0.,1.,0.]),cam); right/=np.linalg.norm(right)
up=np.cross(cam,right)
verts=np.array([[-1,-1,-1],[1,-1,-1],[1,1,-1],[-1,1,-1],[-1,-1,1],[1,-1,1],[1,1,1],[-1,1,1]],float)
faces=[(0,3,2,1),(4,5,6,7),(0,4,7,3),(1,2,6,5),(0,1,5,4),(3,7,6,2)]
light=np.array([-.55,.83,1.]);light/=np.linalg.norm(light)
def render(name,t,frame):
 zbuf=np.full((H,W),-1e10); pix=np.zeros((H,W,4),np.uint8); a=pose(name,t)
 for b in boxes:
  group=b['group']; center=np.array(b['c']); size=np.array(b['s']); key='head' if group in ('eyes','mouth') else group
  # Blink only on idle frames (one in each 8-frame loop, not every few seconds of gameplay).
  if group=='eyes' and name=='idle' and frame==7:
   center[1]=15.9+(center[1]-15.9)*.13; size[1]*=.13
  v=verts*size/2+center
  if key in a:
   pivot=np.array(PIV[key]);v=(v-pivot)@rot(*a[key]).T+pivot
  v[:,1]+=0.13*math.sin(2*math.pi*t)
  points=np.stack([v@right*scale+64, 119-(v@up)*scale,v@cam],axis=1)
  color=np.array(tuple(int(P[b['mat']][i:i+2],16) for i in (1,3,5)))
  for f in faces:
   normal=np.cross(v[f[1]]-v[f[0]],v[f[2]]-v[f[0]])
   normal/=np.linalg.norm(normal)
   if normal@cam<=0:continue
   brightness=.57+.45*max(0,normal@light)
   rgb=np.clip(color*brightness+np.array([6,2,7]),0,255).astype(np.uint8)
   for ids in [(f[0],f[1],f[2]),(f[0],f[2],f[3])]:
    p=points[list(ids)]; x0=max(0,int(np.floor(p[:,0].min())));x1=min(W-1,int(np.ceil(p[:,0].max())))
    y0=max(0,int(np.floor(p[:,1].min())));y1=min(H-1,int(np.ceil(p[:,1].max())))
    if x1<x0 or y1<y0:continue
    xx,yy=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
    den=(p[1,1]-p[2,1])*(p[0,0]-p[2,0])+(p[2,0]-p[1,0])*(p[0,1]-p[2,1])
    if abs(den)<1e-9:continue
    A=((p[1,1]-p[2,1])*(xx-p[2,0])+(p[2,0]-p[1,0])*(yy-p[2,1]))/den
    B=((p[2,1]-p[0,1])*(xx-p[2,0])+(p[0,0]-p[2,0])*(yy-p[2,1]))/den
    C=1-A-B; z=A*p[0,2]+B*p[1,2]+C*p[2,2]
    sub=zbuf[y0:y1+1,x0:x1+1]; mask=(A>=-1e-6)&(B>=-1e-6)&(C>=-1e-6)&(z>sub)
    sub[mask]=z[mask];target=pix[y0:y1+1,x0:x1+1];target[mask,:3]=rgb;target[mask,3]=255
 im=Image.fromarray(pix)
 # one-pixel outline enhances silhouette.
 alpha=pix[:,:,3]>0; outline=np.zeros_like(alpha)
 for dx,dy in [(1,0),(-1,0),(0,1),(0,-1)]:
  outline|=np.roll(np.roll(alpha,dx,axis=1),dy,axis=0)
 outline &= ~alpha
 pix[outline]=[31,17,34,255]
 return Image.fromarray(pix)

atlas=Image.new('RGBA',(1024,1024))
for row,name in enumerate(NAMES):
 for frame in range(8):
  atlas.paste(render(name,frame/7 if name in ('sip','offer','card') else frame/8,frame),(frame*128,row*128))
atlas.save(OUT/'demon_atlas.png')
# Source asset: Blockbench free-form model with a palette texture and bone groups.
def uid(n):return str(uuid.uuid5(uuid.NAMESPACE_URL,'nymora-tavern:'+n))
palette=Image.new('RGBA',(128,128)); pd=ImageDraw.Draw(palette); uvs={}
for i,(k,v) in enumerate(P.items()):
 x=(i%8)*16;y=(i//8)*16;pd.rectangle((x,y,x+15,y+15),fill=v);uvs[k]=[x+1,y+1,x+15,y+15]
palette.save(ROOT/'art/demon_palette.png')
import base64,io
buf=io.BytesIO();palette.save(buf,format='PNG')
elements=[]; grouped={}
for b in boxes:
 c=np.array(b['c']);s=np.array(b['s']); eid=uid(b['name'])
 elements.append({'name':b['name'],'from':(c-s/2).tolist(),'to':(c+s/2).tolist(),'origin':c.tolist(),'rotation':[0,0,0],'uuid':eid,'type':'cube','faces':{k:{'uv':uvs[b['mat']],'texture':0} for k in ['north','south','east','west','up','down']}})
 grouped.setdefault('head' if b['group'] in ('eyes','mouth') else b['group'],[]).append(eid)
groups=[{'name':k,'origin':list(PIV[k]),'rotation':[0,0,0],'uuid':uid('bone_'+k),'children':v} for k,v in grouped.items()]
animations=[]
for name in NAMES:
 animators={}
 for k in ['head','arm_L','arm_R','tail']:
  keys=[]
  for i in range(9):
   t=i/8;ang=pose(name,t)[k]
   keys.append({'channel':'rotation','data_points':[{'x':str(ang[0]),'y':str(ang[1]),'z':str(ang[2])}],'uuid':uid(f'{name}_{k}_{i}'),'time':t,'interpolation':'linear'})
  animators[uid('bone_'+k)]={'name':k,'type':'bone','keyframes':keys}
 animations.append({'uuid':uid('anim_'+name),'name':name,'loop':'loop' if name in ('idle','think','win','lose') else 'once','length':1,'animators':animators})
bb={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'Nymora - Taberneira','resolution':{'width':128,'height':128},'elements':elements,'outliner':groups,'textures':[{'name':'demon_palette.png','id':'0','uuid':uid('palette'),'width':128,'height':128,'uv_width':128,'uv_height':128,'source':'data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode()}],'animations':animations}
(ROOT/'art/demon_tavern.bbmodel').write_text(json.dumps(bb,indent=2),encoding='utf-8')
# animation strip preview from the exact atlas
strip=Image.new('RGBA',(7*128,128),(26,17,28,255))
for row in range(7):
 strip.alpha_composite(atlas.crop((3*128,row*128,4*128,(row+1)*128)),(row*128,0))
strip.resize((7*256,256),Image.Resampling.NEAREST).save(ROOT/'art/animation_strip.png')
print(f'{len(boxes)} cuboids, {len(animations)} animations, atlas {atlas.size}')
