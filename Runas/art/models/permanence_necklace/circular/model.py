from pathlib import Path
from math import *
import json,struct,zlib,uuid,base64
D=Path(__file__).resolve().parent
A=D.parents[2]/'src/main/resources/assets/nymora_runas'
P=D/'previews';P.mkdir(exist_ok=True)
name='colar_da_permanencia'
def png(path,n,p):
 def chunk(t,data):return struct.pack('>I',len(data))+t+data+struct.pack('>I',zlib.crc32(t+data))
 path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',n,n,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(b'\0'+b''.join(p[i:i+n]) for i in range(0,n*n,n)),9))+chunk(b'IEND',b''))
pal='301d17 51341f 80512d a97440 c99a58 ead09a 21122f 321b49 60358a 9361c8 bc8ceb e7d3ff 332c31 534550 74543d 251f26'.split()
def rgba(i,f=1):return bytes([min(255,round(v*f)) for v in bytes.fromhex(pal[i])]+[255])
def tex(i,x,y):
 if i>=12:return rgba(i)
 # Four painted material swatches, bevels and amethyst cleavage
 if 7<=i<=10:
  k=1 if x+y<5 or (x in (2,3) and y==3) else -1 if x+y>=10 or x>=6 else 0
 elif i in (2,3,4):
  k=1 if y==0 or (x<2 and y<4) else -1 if y>=6 or x==7 else 0
 else:k=0
 return rgba(i+k)
atlas=[tex((x//8+y//8*8)%16,x%8,y%8) for y in range(64) for x in range(64)]
png(D/(name+'.png'),64,atlas)
png(D/'emissive.png',64,[rgba(5) if i//512==0 and (i%64)//8==5 else atlas[i] if i//512==1 and (i%64)//8 in (2,3) else bytes(4) for i in range(4096)])
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'nymora:'+s))
groups={}
def group(s,parent=None,origin=(0,0,0)):
 g=dict(name=s,uuid=uid(s),origin=origin,rotation=[0]*3,children=[],export=True,visibility=True)
 groups[s]=g
 if parent:groups[parent]['children'].append(g)

group('root')
for g in ('chain_left','chain_right','chain_back','connectors'):group(g,'root')
pivot=(0,-3.16,-2.78)
anchor=(0,-5.20,-3.28)
group('pendant_pivot','root',pivot)
for g in ('outer_frame','inner_frame','crystal','crystal_core','absorption_anchor'):
 group(g,'pendant_pivot',anchor if g in ('crystal_core','absorption_anchor') else (0,-5.2,-2.85))
elements=[];quads=[]
def box(g,c,d,i,rot=0,ry=0):
 a,b=radians(rot),radians(ry)
 def turn(x,y,z):
  x,y=x*cos(a)-y*sin(a),x*sin(a)+y*cos(a)
  return (c[0]+x*cos(b)+z*sin(b),c[1]+y,c[2]+z*cos(b)-x*sin(b))
 v=[turn(*[(1 if k>>j&1 else -1)*d[j]/2 for j in range(3)]) for k in range(8)]
 faces={}
 for side,idx in zip(['north','south','up','down','west','east'],[(0,2,3,1),(4,5,7,6),(2,6,7,3),(0,1,5,4),(0,4,6,2),(1,3,7,5)]):
  mat=i if side in ['north','up'] else max(i//6*6,i-1)
  u=mat%8*8;w=mat//8*8
  faces[side]=dict(uv=[u,w,u+8,w+8],texture=0)
  quads.append((g,mat,[v[k] for k in idx]))
 if g=='dummy':return
 num=len(elements);key=uid(str(num))
 elements.append({'name':g+'_'+str(num),'type':'cube','uuid':key,'from':[x-y/2 for x,y in zip(c,d)],'to':[x+y/2 for x,y in zip(c,d)],'origin':c,'rotation':[0,ry,rot],'faces':faces,'box_uv':False,'autouv':0})
 groups[g]['children'].append(key)
def bar(g,x,y,z,X,Y,w,h,i):
 box(g,((x+X)/2,(y+Y)/2,z),(hypot(X-x,Y-y)+.035,w,h),i,degrees(atan2(Y-y,X-x)))

def ring(g,r,w,z,depth,mat,n=24):
 for i in range(n):
  a=2*pi*i/n
  box(g,(r*sin(a),-5.2+r*cos(a),z),(2*r*tan(pi/n)+.008,w,depth),mat,-degrees(a))
ring('outer_frame',1.30,.20,-2.79,.25,2)
ring('outer_frame',1.373,.067,-2.934,.07,4)
ring('inner_frame',1.044,.32,-2.82,.17,1)
ring('inner_frame',.888,.094,-2.965,.15,4,16)
ring('inner_frame',.741,.18,-2.948,.18,2,16)
for angle in (0,45):
 box('crystal',(0,-5.2,-2.95),(1.05,1.05,.115),7,angle)
# Stepped octagonal gem with raised split facets
for i in range(8):
 a=i*pi/4
 for r,w,z,mat in [(.524,.31,-3.054,[10,9,8,7,7,8,9,10]),(.315,.20,-3.182,[9,8,9,8,8,9,10,9])]:
  box('crystal',(r*sin(a),-5.2+r*cos(a),z),(r*.93,w,.22),mat[i],-i*45)
box('crystal_core',anchor,(.49,.49,.29),10)
box('crystal_core',(-.088,-5.11,-3.44),(.132,.112,.036),11)
import re
signs=re.findall(r'new Glyph\("([a-z]+)",[\d.]+,new int\[\]\[\](\{.*?\})\)',(D.parents[3]/'src/main/java/br/com/nymora/runas/Penmanship.java').read_text(encoding='utf8'))
assert len(signs)>=6
for i,(sign,paths) in enumerate(signs[:6]):
 a=radians(i*60+30)
 def loc(x,y,z):return (x*cos(a)+y*sin(a),-5.2-x*sin(a)+y*cos(a),z)
 g='rune_%02d'%(i+1)
 group(g,'pendant_pivot',loc(0,1.22,-3))
 for w,h,z,depth,m in [(.61,.63,-2.988,.16,3),(.51,.535,-3.080,.04,0)]:
  box(g,loc(0,1.22,z),(w,h,depth),m,-degrees(a))
 for side in (-1,1):
  box(g,loc(side*.31,1.22,-3.045),(.064,.34,.155),4,-degrees(a))
 for path in json.loads(paths.replace('{','[').replace('}',']')):
  points=[loc((x-8)*.028,1.22+(8-y)*.028,-3.125) for x,y in zip(path[::2],path[1::2])]
  for (x,y,z),(X,Y,Z) in zip(points,points[1:]):bar(g,x,y,z,X,Y,.046,.041,5)
 b=a-pi/6
 box('outer_frame',(1.145*sin(b),-5.2+1.145*cos(b),-3.01),(.255,.255,.175),4,45-degrees(b))
 box('outer_frame',(1.145*sin(b),-5.2+1.145*cos(b),-3.115),(.158,.158,.105),9,45-degrees(b))
# Hollow links. Local X points along the chain.
def link(g,p,q,k):
 x,y,z=[(i+j)/2 for i,j in zip(p,q)]
 dx,dy,dz=[j-i for i,j in zip(p,q)]
 a=atan2(dy,hypot(dx,dz));b=atan2(-dz,dx)
 length=dist(p,q)+.102
 w,h=(.24,.065) if k%2==0 else (.11,.18)
 for side in (-1,1):
  for u,v,l,t in [(0,side*w/2,length,.058),(side*length/2,0,.064,w)]:
   r=u*cos(a)-v*sin(a)
   box(g,(x+r*cos(b),y+u*sin(a)+v*cos(a),z-r*sin(b)),(l,t,h),3 if side<0 else 4,degrees(a),degrees(b))
for side in (-1,1):
 pts=[(0,-3.25,-2.77),(.48,-3.02,-2.74),(.94,-2.74,-2.71),(1.38,-2.40,-2.69),(1.77,-2.02,-2.66),(2.09,-1.57,-2.63),(2.36,-1.1,-2.6),(2.55,-.59,-2.57),(2.64,-.08,-2.54),(2.7,.16,-2.1),(2.71,.17,-1.58),(2.68,.16,-1.05),(2.66,.16,-.52),(2.63,.16,0),(2.58,.16,.53),(2.5,.16,1.05),(2.34,.16,1.56),(2.05,.16,2.01),(1.59,.16,2.32),(1.07,.16,2.48),(.54,.16,2.55),(0,.16,2.56)]
 pts=[(side*x,y,z) for x,y,z in pts]
 for k,(p,q) in enumerate(zip(pts,pts[1:])):link('chain_back' if k>=13 else 'chain_left' if side<0 else 'chain_right',p,q,k)
 for n in (3,6):
  x,y,z=pts[n]
  box('connectors',(x,y,z-.08),(.33,.33,.23),3,45)
  box('connectors',(x,y,z-.22),(.20,.20,.13),9,45)
for side in (-1,1):
 box('connectors',(side*.128,-3.45,-2.78),(.084,.56,.18),4)
 box('outer_frame',(side*.15,-3.79,-2.83),(.12,.39,.23),3,side*30)
 box('outer_frame',(side*.105,-6.67,-2.84),(.10,.37,.17),4,-side*33)
box('connectors',(0,-3.2,-2.78),(.32,.112,.22),4)
box('outer_frame',(0,-3.73,-2.938),(.29,.29,.175),4,45)
box('outer_frame',(0,-6.85,-2.87),(.195,.195,.19),9,45)
data=dict(meta=dict(format_version='4.10',model_format='free',box_uv=False),name=name,resolution=dict(width=64,height=64),elements=elements,outliner=[groups['root']],textures=[dict(name=name+'.png',id='0',uuid=uid('texture'),width=64,height=64,uv_width=64,uv_height=64,source='data:image/png;base64,'+base64.b64encode((D/(name+'.png')).read_bytes()).decode())])
(D/(name+'.bbmodel')).write_text(json.dumps(data,indent=1))
def render(title,n,scale,rot,mid,lit=False,icon=False):
 p=[bytes(4) if icon else bytes.fromhex('18151eff')]*(n*n);zbuf=[1e5]*(n*n)
 a=radians(rot)
 def screen(q):
  x,y,z=q
  return (n/2+(x*cos(a)-z*sin(a))*scale,n/2-(y+mid)*scale,x*sin(a)+z*cos(a))
 for g,i,vs in quads:
  if icon and g=='dummy':continue
  vs=list(map(screen,vs))
  x,y,z=vs[0];dx,dy,dz=[vs[1][k]-vs[0][k] for k in range(3)];ex,ey,ez=[vs[3][k]-vs[0][k] for k in range(3)]
  det=dx*ey-ex*dy
  if abs(det)<.00001:continue
  for j in range(max(0,int(min(v[1] for v in vs))),min(n,int(max(v[1] for v in vs))+1)):
   for k in range(max(0,int(min(v[0] for v in vs))),min(n,int(max(v[0] for v in vs))+1)):
    u=((k+.5-x)*ey-(j+.5-y)*ex)/det;v=((j+.5-y)*dx-(k+.5-x)*dy)/det
    depth=z+u*dz+v*ez;l=j*n+k
    if min(u,v)>=0 and max(u,v)<1 and depth<zbuf[l]:
     zbuf[l]=depth
     p[l]=tex(min(11,i+(1 if lit and g in ('crystal','crystal_core') and 8<=i<=10 else 0)),min(7,int(v*8)),min(7,int((1-u)*8))) if g!='dummy' else rgba(i)
 png(title,n,p)

ids={e['uuid'] for e in elements}
refs=[v for g in groups.values() for v in g['children'] if isinstance(v,str)]
assert set(refs)==ids and len(refs)==len(elements)==len(ids)
assert all(len(e['faces'])==6 and all(0<=x<=64 for f in e['faces'].values() for x in f['uv']) for e in elements)
assert all(all(x<y for x,y in zip(e['from'],e['to'])) for e in elements)
assert groups['absorption_anchor']['origin']==anchor
width=2*max(abs(x) for g,i,vs in quads if g in ("outer_frame","inner_frame") or g.startswith("rune_") for x,y,z in vs)
assert .35<=width/8<=.40
assert all(len(groups["rune_%02d"%n]["children"])>4 for n in range(1,7))
print(len(elements),len(groups),width/8)
for title,r in [('frente',0),('lateral',90),('perspectiva',34)]:render(P/(title+'.png'),480,60,r,3.4)
for lit in [False,True]:render(P/('energizado.png' if lit else 'cristal.png'),400,103,0,5.2,lit)
box('dummy',(0,-6,0),(8,12,4),13)
box('dummy',(0,4,0),(8,8,8),14)
for s in [-1,1]:box('dummy',(s*6,-6,0),(4,12,4),12)
render(P/'equipado.png',400,18,17,2)
