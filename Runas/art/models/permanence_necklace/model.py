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
 k=1 if y==0 or x==0 and y<5 or (x,y) in [(2,2),(3,2),(5,4)] else -1 if y==7 or x==7 or (x,y) in [(1,6),(2,6),(6,3)] else 0
 if i>=7 and i<=10:k=1 if x==0 and y<4 else 0
 return rgba(max(i//6*6,min(i//6*6+5,i+k)))
atlas=[tex((x//8+y//8*8)%12,x%8,y%8) for y in range(64) for x in range(64)]
png(D/(name+'.png'),64,atlas)
(A/'textures/entity').mkdir(exist_ok=True)
png(A/'textures/entity/permanence.png',64,atlas)
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'nymora:'+s))
groups={}
def group(s,parent=None,origin=(0,0,0)):
 g=dict(name=s,uuid=uid(s),origin=origin,rotation=[0]*3,children=[],export=True,visibility=True)
 groups[s]=g
 if parent:groups[parent]['children'].append(g)
group('root');group('necklace','root')
for s in ['chain_left','chain_right','chain_back','chain_connectors']:group(s,'necklace')
pivot=(0,-3.25,-2.75);anchor=(0,-5.6,-3.62)
group('pendant_pivot','necklace',pivot)
for s in ['pendant_base','pendant_frame','pendant_details','crystal','crystal_core','rune','emissive_details']:group(s,'pendant_pivot',pivot)
group('absorption_anchor','crystal_core',anchor)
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
for sign in [-1,1]:
 g='chain_left' if sign<0 else 'chain_right'
 pts=[(sign*x,y) for x,y in [(2.94,-.08),(2.61,-.83),(2.19,-1.54),(1.59,-2.17),(.9,-2.67),(.25,-2.98)]]
 for k,((x,y),(X,Y)) in enumerate(zip(pts,pts[1:])):
  z=-2.58-.03*k
  if k%2:bar(g,x,y,z,X,Y,.19,.32,3)
  else:
   # open, bevelled links
   for s in [-1,1]:
    xx=(x+X)/2+s*(Y-y)*.19;yy=(y+Y)/2-s*(X-x)*.19
    bar(g,x,y,z,xx,yy,.112,.18,4)
    bar(g,xx,yy,z,X,Y,.112,.18,3)
  box('chain_connectors',(x,y,z),(.28,.28,.31),4,45)
 for k in range(7):
  box(g,(sign*(2.94-.23*sin(pi*k/6)),.13,-2.27+k*.76),(.22,.23+.12*(k%2),.91),3+k%2,0,sign*(10-3*k))
 for k in range(4):box('chain_back',(sign*(.39+k*.74),-.13+.045*k,2.57),(.86,.26,.26),3+k%2,sign*4)
 box('chain_connectors',(sign*2.94,.09,-2.56),(.28,.36,.34),4,45)
 box('chain_connectors',(sign*2.94,.02,2.53),(.34,.34,.36),4,45)
 box('chain_connectors',(sign*.18,-3.17,-2.77),(.16,.61,.32),4,sign*18)
 for s in [-1,1]:
  bar('pendant_base',0,-5.6+s*2.15,-2.77,sign*1.64,-5.6,.39,.32,1)
  bar('pendant_frame',0,-5.6+s*2.15,-2.99,sign*1.64,-5.6,.19,.19,4)
  bar('rune',0,-5.6+s*1.52,-3.312,sign*1.303,-5.6,.135,.15,5)
  bar('pendant_details',sign*1.42,-5.6+s*.21,-3.08,sign*1.68,-5.6+s*.58,.13,.17,3)
 box('pendant_details',(sign*1.65,-5.6,-3.13),(.44,.44,.36),4,45)
 box('emissive_details',(sign*1.65,-5.6,-3.35),(.19,.19,.12),9,45)
 box('pendant_details',(0,-5.6+sign*2.04,-3.05),(.47,.47,.38),4,45)
box('pendant_base',(0,-5.6,-2.88),(1.95,1.95,.36),0,45)
for i in range(-6,7):
 w=.14+(6-abs(i))*.159
 for s in [-1,1]:
  box('crystal',(s*w/2,-5.6+i*.212,-3.14-w*.15),(w,.216,.26),max(7,9+(s<0)-(abs(i)//3)),0,s*14)
box('crystal_core',(0,-5.6,-3.62),(.48,.48,.154),10,45)
box('rune',(0,-5.6,-3.713),(.435,.105,.034),11)
assert len(set(e['uuid'] for e in elements))==len(elements)
assert all(0<=x<=64 for e in elements for f in e['faces'].values() for x in f['uv'])
data=dict(meta=dict(format_version='4.10',model_format='free',box_uv=False),name=name,resolution=dict(width=64,height=64),elements=elements,outliner=[groups['root']],textures=[dict(name=name+'.png',id='0',uuid=uid('texture'),width=64,height=64,uv_width=64,uv_height=64,source='data:image/png;base64,'+base64.b64encode((D/(name+'.png')).read_bytes()).decode())])
(D/(name+'.bbmodel')).write_text(json.dumps(data,indent=1))
with (A/'permanence.bin').open('wb') as f:
 f.write(struct.pack('>6fi',*pivot,*anchor,len(quads)))
 for g,i,vs in quads:
  f.write(bytes([0 if g.startswith('chain') else 2 if g in ['crystal','emissive_details','crystal_core'] else 1,i]))
  for v in vs:f.write(struct.pack('>fff',*v))
print(len(elements),len(quads),anchor)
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
     p[l]=tex(min(11,i+(2 if lit and 7<=i<=10 else 0)),int(u*8),int(v*8)) if g!='dummy' else rgba(i)
 png(title,n,p)
for title,r in [('frente',0),('lateral',90),('perspectiva',34)]:render(P/(title+'.png'),320,32,r,4)
for lit in [False,True]:render(P/('energizado.png' if lit else 'cristal.png'),240,46,0,5.55,lit)
# Hand-pixelled silhouette. Mirror the bezel, then light the facets from the left.
rows=[
'...0143.........','...1531.........','...1342.........','....1531........','....0243........',
'.....1432.......','......1531......','.......242......','.......0431.....','........1542....',
'.........1234100','...........12543','............0145','.............054',
'............1431','...........14307','..........143079','.........143079a',
'........143079ab','.......143079abb','......154079aaab','.......1430789aa',
'........14307899','.........1430789','..........143078','...........14307',
'............1431','.............154','..............13']
icon=[bytes(4)]*1024
for y,row in enumerate(rows,2):
 for x,ch in enumerate(row):
  if ch=='.':continue
  mat=int(ch,16)
  icon[y*32+x]=rgba(mat)
  icon[y*32+31-x]=rgba(max(7,mat-2) if mat>=7 else max(0,mat-1))
png(A/'textures/item/permanence_necklace.png',32,icon)
render(A/'textures/codex/necklace.png',128,14,0,3.86,False,True)
box('dummy',(0,-6,0),(8,12,4),13)
box('dummy',(0,4,0),(8,8,8),14)
for s in [-1,1]:box('dummy',(s*6,-6,0),(4,12,4),12)
render(P/'equipado.png',400,18,17,2)
