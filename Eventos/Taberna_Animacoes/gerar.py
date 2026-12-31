import json, math, uuid, pathlib, base64, io, copy
from PIL import Image, ImageDraw, ImageFont
import numpy as np
P=pathlib.Path(__file__).resolve().parent
def uid(s): return str(uuid.uuid5(uuid.NAMESPACE_URL,'nymora-tavern-animation/'+s))
def v(x=0,y=0,z=0): return [x,y,z]
bones={'root':(None,v(0,12,0)),'body':('root',v(0,12,0)),'head':('body',v(0,24,0)),
'right_arm':('body',v(-6,22,0)),'left_arm':('body',v(6,22,0)),
'right_leg':('root',v(-2,12,0)),'left_leg':('root',v(2,12,0)),
'right_grip':('right_arm',v(-6,11,0)),'left_grip':('left_arm',v(6,11,0)),'camera':('head',v(0,29,0))}
def pose(**kw):
 d={b:{'rotation':v(),'position':v()} for b in bones}
 for b,r in {'right_leg':v(-90,0,-3),'left_leg':v(-90,0,3),'right_arm':v(-25,0,-5),'left_arm':v(-25,0,5),'body':v(3),'head':v(5)}.items(): d[b]['rotation']=r
 for b,val in kw.items():
  if isinstance(val,dict): d[b].update(val)
  else: d[b]['rotation']=val
 return d
idle=pose()
def a(x,z=0,y=0): return v(x,y,z)
# Angles use model Y-up, facing +Z. Wrist is the rigid vanilla arm endpoint.
seq={
'idle':(3.0,'loop',[(0,idle),(1.5,pose(body=v(1),head=v(3),right_arm=a(-27,-5),left_arm=a(-27,5))),(3,idle)]),
'drink':(3.2,'once',[(0,idle),(.35,pose(body=v(13),head=v(13),right_arm=a(-48,8),left_arm=a(-30,4))),(.65,pose(body=v(16),head=v(15),right_arm=a(-65,12))), (1.2,pose(body=v(1),head=v(-5),right_arm=a(-115,-35))), (1.55,pose(body=v(-6),head=v(-18),right_arm=a(-133,-42))), (2.0,pose(body=v(-5),head=v(-15),right_arm=a(-132,-41))), (2.25,pose(head=v(0),right_arm=a(-107,-25))), (2.8,pose(body=v(15),head=v(13),right_arm=a(-65,12))), (3.2,idle)]),
'card':(2.6,'once',[(0,idle),(.35,pose(body=v(14),head=v(18),right_arm=a(-55,14))),(.6,pose(body=v(15),head=v(19),right_arm=a(-65,12))), (1.1,pose(head=v(17),right_arm=a(-100,-26),left_arm=a(-87,-18))), (1.6,pose(head=v(13),right_arm=a(-103,-26),left_arm=a(-89,-18))), (2.05,pose(body=v(13),head=v(12),right_arm=a(-70,12))), (2.25,pose(body=v(15),head=v(15),right_arm=a(-65,12))), (2.6,idle)]),
'dizzy':(2.8,'loop',[(0,idle),(.65,pose(body=v(-4,0,-9),head=v(-9,12,-12),right_arm=a(-34,-13),left_arm=a(-18,12))), (1.35,pose(body=v(6,0,10),head=v(12,-10,14),right_arm=a(-20,-8),left_arm=a(-40,18))), (2.1,pose(body=v(-5,0,-6),head=v(-6,8,-13))), (2.8,idle)]),
'defeat':(3.4,'hold',[(0,idle),(.45,pose(body=v(-8,0,-9),head=v(-12,8,-12))),(.85,pose(body=v(8,0,10),head=v(12,-8,12),right_arm=a(-58,-22),left_arm=a(-58,22))), (1.25,pose(body=v(-24),head=v(-17),right_arm=a(-85,-20),left_arm=a(-80,20))), (1.65,pose(root={'rotation':v(-48),'position':v(0,-2,-4)},body=v(-9),head=v(-6),right_arm=a(-65,-37),left_arm=a(-65,37))), (2.1,pose(root={'rotation':v(-88),'position':v(0,-8,-14)},body=v(0),head=v(5),right_arm=a(-25,-55),left_arm=a(-25,55),right_leg=v(-15,0,-8),left_leg=v(-20,0,8))), (2.5,pose(root={'rotation':v(-88),'position':v(0,-8,-14)},right_arm=a(-18,-58),left_arm=a(-18,58),right_leg=v(-8,0,-8),left_leg=v(-12,0,8))), (3.4,pose(root={'rotation':v(-88),'position':v(0,-8,-14)},right_arm=a(-18,-58),left_arm=a(-18,58),right_leg=v(-8,0,-8),left_leg=v(-12,0,8)))]),
'victory':(2.2,'once',[(0,idle),(.45,pose(head=v(-9),right_arm=a(-145,-25),left_arm=a(-135,25))), (.85,pose(body=v(-4),head=v(-10),right_arm=a(-168,-20),left_arm=a(-158,20))), (1.25,pose(head=v(-5),right_arm=a(-147,-25),left_arm=a(-145,25))), (2.2,idle)])}
events={'idle':{},'drink':{'grab':.65,'sip_start':1.55,'sip_end':2.0,'release':2.8},'card':{'grab':.6,'inspect':1.1,'activate':2.05,'release':2.25},'dizzy':{},'defeat':{'chair_tilt':1.25,'fall':1.65,'land':2.1,'restore_control_after':3.4},'victory':{}}
colors={'head':'#d6a27d','body':'#78405e','right_arm':'#b07957','left_arm':'#b07957','right_leg':'#394758','left_leg':'#394758'}
def geom(slim):
 w=3 if slim else 4
 return {'head':([-4,24,-4],[4,32,4]),'body':([-4,12,-2],[4,24,2]),'right_arm':([-4-w,10,-2],[-4,22,2]),'left_arm':([4,10,-2],[4+w,22,2]),'right_leg':([-4,0,-2],[0,12,2]),'left_leg':([0,0,-2],[4,12,2])}
def make(slim):
 name='slim' if slim else 'classic'; g=geom(slim)
 tex=Image.new('RGBA',(64,64)); dr=ImageDraw.Draw(tex)
 for i,(b,c) in enumerate(colors.items()): dr.rectangle((i*8,0,i*8+7,15),fill=c);dr.rectangle((i*8,0,i*8+7,2),fill='#29222c')
 buf=io.BytesIO();tex.save(buf,format='PNG');src='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode()
 elems=[]
 def pivot(b):
  p=bones[b][1][:]
  if slim and ('arm' in b or 'grip' in b): p[0]=math.copysign(5.5,p[0])
  return p
 for i,(b,(lo,hi)) in enumerate(g.items()):
  elems.append(dict(name=b+'_mesh',uuid=uid(name+b+'mesh'),type='cube',**{'from':lo,'to':hi},origin=pivot(b),rotation=v(),faces={f:{'uv':[i*8,0,i*8+8,16],'texture':0} for f in ['north','south','east','west','up','down']}))
 def group(b):
  return {'name':b,'uuid':uid(name+b),'origin':pivot(b),'rotation':v(),'children':([uid(name+b+'mesh')] if b in g else [])+[group(k) for k,(parent,_) in bones.items() if parent==b]}
 animations=[]
 for tag,(length,loop,keys) in seq.items():
  for mode in ['tp','fp']:
   an={'name':tag+'_'+mode,'uuid':uid(name+tag+mode),'length':length,'loop':loop,'animators':{}}
   for b in bones:
    if mode=='fp' and b not in ('right_arm','left_arm','head','root','body','camera'): continue
    kfs=[]
    for ch in ['rotation','position']:
     for idx,(t,p) in enumerate(keys):
      val=p[b][ch]
      kfs.append({'uuid':uid(name+tag+mode+b+ch+str(idx)),'channel':ch,'data_points':[dict(zip('xyz',map(str,val)))],'time':t,'interpolation':'linear'})
    an['animators'][uid(name+b)]={'name':b,'type':'bone','keyframes':kfs}
   animations.append(an)
 data={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'nymora_player_'+name,'resolution':{'width':64,'height':64},'elements':elems,'outliner':[group('root')],'textures':[{'name':'rig_debug.png','uuid':uid(name+'texture'),'id':'0','source':src,'mode':'bitmap','width':64,'height':64,'uv_width':64,'uv_height':64,'saved':True}],'animations':animations}
 (P/f'player_{name}_anim.bbmodel').write_text(json.dumps(data,indent=2))
for slim in (False,True): make(slim)
manifest={'format':'nymora reference animation v1','space':{'units':'Blockbench pixels; 16 px/block','up':'+Y','forward':'+Z','rotation':'degrees XYZ; convert to renderer convention once','origin':'pelvis (0,12,0) in rig; align with actual seat, not arbitrary offset'},'bones':bones,'animations':{k:{'duration_seconds':l,'loop':o,'events_seconds':events[k],'keyposes':[{'time':t,'bones':p} for t,p in ks]} for k,(l,o,ks) in seq.items()},'grip':{'right':'right_grip','left':'left_grip','note':'attach actual goblet/card using calibrated local transform and maintain object orientation; transfer on grab/release events'},'fp':'Use arm tracks and derive camera from head/root; do not render body/legs in first person. FP clips are source variants, not final Minecraft viewmodel calibration.'}
(P/'animation_tracks.json').write_text(json.dumps(manifest,indent=2))
# Preview renderer: renders the same interpolated bones, with explicit proxy furniture and cup, not game assets.
def rot(a):
 x,y,z=np.radians(a); c,s=np.cos,np.sin
 return np.array([[c(z),-s(z),0],[s(z),c(z),0],[0,0,1]])@np.array([[c(y),0,s(y)],[0,1,0],[-s(y),0,c(y)]])@np.array([[1,0,0],[0,c(x),-s(x)],[0,s(x),c(x)]])
def sample(keys,t):
 for (ta,pa),(tb,pb) in zip(keys,keys[1:]):
  if t<=tb:
   f=max(0,min(1,(t-ta)/(tb-ta)));return {b:{ch:np.array(pa[b][ch])*(1-f)+np.array(pb[b][ch])*f for ch in pa[b]} for b in bones}
 return keys[-1][1]
def transforms(p):
 m={}
 for b,(parent,origin) in bones.items():
  q=np.array(origin);r=rot(p[b]['rotation']);d=np.array(p[b]['position']);local=(r,q+d-r@q)
  if parent:
   pr,pt=m[parent];m[b]=(pr@r,pr@local[1]+pt)
  else:m[b]=local
 return m
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',14)
bold=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',20)
def render(tag,t,W=380,H=285):
 p=sample(seq[tag][2],t);m=transforms(p);im=Image.new('RGB',(W,H),'#241e29');d=ImageDraw.Draw(im)
 view=np.array([.83,.45,.53]);view/=np.linalg.norm(view);right=np.cross([0,1,0],view);right/=np.linalg.norm(right);up=np.cross(view,right)
 target=np.array([0,13,4]);scale=5.5
 def project(q):
  a=q-target;return (W*.50+scale*a@right,H*.52-scale*a@up)
 polys=[]
 def box(lo,hi,color,R=None,T=None):
  pts=np.array([[x,y,z] for x in [lo[0],hi[0]] for y in [lo[1],hi[1]] for z in [lo[2],hi[2]]])
  if R is not None:pts=(R@pts.T).T+T
  for f,k in [([0,1,3,2],.65),([4,6,7,5],.85),([0,4,5,1],.55),([2,3,7,6],1.1),([0,2,6,4],.76),([1,5,7,3],.96)]:
   a=pts[f];rgb=tuple(min(255,int(int(color[i:i+2],16)*k)) for i in (1,3,5));polys.append((a.mean(0)@view,[project(q) for q in a],rgb))
 # table proxy to player front, chair proxy rotates in defeat
 rr,tt=(m['root'] if tag=='defeat' else (np.eye(3),np.zeros(3)))
 for lo,hi in [([-6,10,-5],[6,12,5]),([-6,12,-6],[6,27,-4]),([-6,0,-5],[-4,10,-3]),([4,0,-5],[6,10,-3]),([-6,0,3],[-4,10,5]),([4,0,3],[6,10,5])]:box(lo,hi,'#805238',rr,tt)
 box([-13,16,9],[13,18,25],'#906044')
 for x in [-12,10]:
  for z in [10,22]:box([x,0,z],[x+2,16,z+2],'#69432d')
 for b,(lo,hi) in geom(False).items():box(lo,hi,colors[b],*m[b])
 if tag in ['drink','card']:
  e=events[tag]; grab=e['grab']; end=e['release']; R,T=m['right_grip'];hand=R@np.array(bones['right_grip'][1])+T
  pos=hand+np.array([0,1,0]) if grab<=t<=end else np.array([-5,18,14])
  if tag=='drink':
   angle= -70 if 1.5<=t<=2 else 0; r=rot([angle,0,0]); pos=hand-r@np.array([0,1.6,0]) if grab<=t<=end else np.array([-5,18,11])
   for lo,hi,c in [([-1.8,0,-1.8],[1.8,.5,1.8],'#bb8743'),([-.5,.5,-.5],[.5,2.5,.5],'#c59a54'),([-2,2.5,-2],[2,5,2],'#d9aa52'),([-1.6,5,-1.6],[1.6,5.2,1.6],'#8c294f')]:box(lo,hi,c,r,pos)
  else:box([-.12,-1,-1.6],[.12,3,1.6],'#bca66c',rot([0,0,-15]),pos)
 # ground guide
 d.line([project(np.array([-25,0,0])),project(np.array([25,0,0]))],fill='#514353',width=2)
 for _,xy,c in sorted(polys,key=lambda x:x[0]):d.polygon(xy,fill=c,outline='#35272d')
 d.text((12,8),tag.upper()+f'  {t:.2f}s',font=bold,fill='#f4d49f')
 d.text((12,H-22),'Rig de referência • objetos provisórios',font=font,fill='#c9b7c6')
 return im
frames=[]
for k in ['idle','drink','card','dizzy','defeat','victory']:
 dur=seq[k][0]
 for t in np.linspace(0,dur,round(dur*10)+1):frames.append(render(k,float(t)))
frames[0].save(P/'Preview-Animacoes-Nymora.gif',save_all=True,append_images=frames[1:],duration=100,loop=0,optimize=True)
sheet=Image.new('RGB',(1140,570),'#241e29')
for i,(k,t) in enumerate([('idle',1),('drink',.65),('drink',1.65),('card',1.3),('dizzy',.65),('defeat',2.15)]):sheet.paste(render(k,t),(i%3*380,i//3*285))
sheet.save(P/'Preview-Animacoes-Nymora.png')
