"""Generate original game textures using hand-transcribed glyph paths from the Nymora proof sheet."""
from PIL import Image, ImageDraw, ImageFilter
from pathlib import Path
import math,json
R=Path(__file__).resolve().parents[1]/'src/main/resources/assets/nymora_runas'
for sub in ['textures/ritual','textures/item','models/item','models/block','blockstates','lang']:
 (R/sub).mkdir(parents=True,exist_ok=True)
S=512; C=256
# Each letter is transcribed from the provided sample; coordinates are in a 24x32 glyph cell.
G={
 'N':([[(11,0),(23,10),(15,20),(15,27)],[(8,7),(8,16),(0,24),(11,32)]],[]),
 'O':([[(10,8),(18,16),(3,28)],[(20,13),(24,17),(7,32)],[(10,8),(1,20)],[(17,17),(22,23),(14,32)]],[(10,4,4,False)]),
 'V':([[(12,7),(19,16),(12,25),(5,16),(12,7)]],[(1,16,1.8,True),(23,16,1.8,True)]),
 'E':([[(4,0),(4,32)]],[(10,10,2,True),(16,16,2,True),(22,23,2,True)]),
 'C':([[(11,0),(11,24)],[(3,19),(19,9)]],[(11,28,4,False)]),
 'A':([[(7,0),(7,32)],[(7,0),(18,9)]],[(7,16,2.5,True)]),
 'U':([[(3,30),(22,3)],[(9,9),(20,18),(12,25),(5,16),(12,9)]],[]),
 'D':([[(12,0),(12,25)],[(2,0),(12,12),(22,0)],[(3,13),(12,21)]],[(12,30,2.4,True)]),
 'S':([[(13,0),(18,5),(12,10),(7,5),(13,0)],[(10,9),(4,15),(23,25),(13,32),(3,25)],[(8,25),(19,13)]],[]),
 'B':([[(5,0),(5,32)],[(12,7),(12,25)]],[(20,16,2,True)]),
 'R':([[(10,0),(10,26)],[(10,13),(16,6),(18,0)],[(16,6),(23,10)],[(2,12),(21,25)]],[(10,30,3,True)]),
 'M':([[(2,11),(12,0),(23,10),(14,22),(14,32)]],[(13,11,2,True)]),
 'I':([[(2,30),(23,2)]],[(2,30,2.2,True),(23,2,2.2,True)]),
 'H':([[(2,15),(19,0)],[(22,18),(6,32)],[(12,8),(17,13),(12,18),(7,13),(12,8)]],[])
}
def canvas():return Image.new('RGBA',(S,S))
def circle(draw,r,color,w):draw.ellipse((C-r,C-r,C+r,C+r),outline=color,width=w)
def pt(r,a):return (C+math.sin(a)*r,C-math.cos(a)*r)
def bezier(a,b,c,d,n=26):
 return [((1-t)**3*a[0]+3*(1-t)**2*t*b[0]+3*(1-t)*t*t*c[0]+t**3*d[0],(1-t)**3*a[1]+3*(1-t)**2*t*b[1]+3*(1-t)*t*t*c[1]+t**3*d[1]) for t in [i/n for i in range(n+1)]]
def glow(mask):
 out=canvas()
 for radius,col,amount in [(7,(255,47,9),.49),(2,(255,98,22),.85)]:
  layer=Image.new('RGBA',(S,S),col+(0,)); layer.putalpha(mask.filter(ImageFilter.GaussianBlur(radius)).point(lambda p:int(p*amount)));out.alpha_composite(layer)
 hot=Image.new('RGBA',(S,S),(255,190,81,0));hot.putalpha(mask);out.alpha_composite(hot)
 return out
def glyph(draw,char,r,a,scale):
 paths,dots=G[char];x,y=pt(r,a)
 def transform(p):
  xx=(p[0]-12)*scale;yy=(p[1]-16)*scale
  return (x+xx*math.cos(a)-yy*math.sin(a),y+xx*math.sin(a)+yy*math.cos(a))
 for path in paths:draw.line([transform(p) for p in path],fill=255,width=max(1,round(scale*2.7)),joint='curve')
 for xx,yy,rr,solid in dots:
  x0,y0=transform((xx,yy));r0=rr*scale;box=(x0-r0,y0-r0,x0+r0,y0+r0)
  if solid:draw.ellipse(box,fill=255)
  else:draw.ellipse(box,outline=255,width=max(1,round(scale*2)))
def mask():return Image.new('L',(S,S))
def save(m,name):g=glow(m);g.save(R/'textures/ritual'/f'{name}.png');return g
base=mask();d=ImageDraw.Draw(base)
for r,w in [(232,4),(224,2),(180,3),(173,2),(126,3),(119,1)]:circle(d,r,255,w)
for i in range(4):
 a=i*math.pi/2;x,y=pt(232,a);size=16
 p=[(x,y-size),(x+size,y),(x,y+size),(x-size,y),(x,y-size)]
 d.line(p,fill=255,width=3);d.line([(x-6,y),(x+6,y)],fill=255,width=2);d.line([(x,y-6),(x,y+6)],fill=255,width=2)
for i in range(8):
 a=(i+.5)*math.pi/4;x,y=pt(151,a);d.ellipse((x-2,y-2,x+2,y+2),fill=255)
baseimg=save(base,'base')
words=['NOVE','CAUDAS','ABREM','O','CAMINHO'];allimg=baseimg.copy();unit=math.tau/(sum(map(len,words))+5*1.1);idx=0
for k,word in enumerate(words):
 m=mask();d=ImageDraw.Draw(m)
 for ch in word:
  glyph(d,ch,202,(idx+.55)*unit,.88);idx+=1
 idx+=1.1
 allimg.alpha_composite(save(m,f'word_{k}'))
seal=mask();d=ImageDraw.Draw(seal)
inner='A BARREIRA NAO CAI';N=len(inner)
for i,ch in enumerate(inner):
 if ch!=' ':glyph(d,ch,149,(i+.5)*math.tau/N,.62)
# nine curved tails in the nucleus, shaped as flame petals
for i in range(9):
 a=i*math.tau/9
 def rot(p):x,y=p;return (C+x*math.cos(a)-y*math.sin(a),C+x*math.sin(a)+y*math.cos(a))
 poly=bezier((0,0),(-39,-27),(-35,-72),(12,-104))+bezier((12,-104),(-5,-64),(42,-42),(0,0))
 d.polygon([rot(p) for p in poly],fill=155)
 d.line([rot(p) for p in poly],fill=255,width=2)
circle(d,10,255,3);d.ellipse((C-3,C-3,C+3,C+3),fill=255)
allimg.alpha_composite(save(seal,'seal'))
wave=mask();d=ImageDraw.Draw(wave)
for r,w in [(236,4),(222,2),(211,1)]:circle(d,r,255,w)
for i in range(32):
 a=i*math.tau/32;d.line([pt(215,a),pt(228,a)],fill=180,width=2)
save(wave,'wave')
# A separate spectral fox sprite; nine individual tails behind its body.
fox=Image.new('RGBA',(S,S));d=ImageDraw.Draw(fox)
for i in range(9):
 a=math.radians(-168+i*19);tip=(256+math.cos(a)*215,300+math.sin(a)*215)
 side=math.cos(a);p=bezier((245,330),(150+90*side,235),(tip[0]-45*side,tip[1]+45),tip)+bezier(tip,(tip[0]+40*side,tip[1]+40),(285+65*side,253),(270,330))
 d.polygon(p,fill=(245,86+9*i,27,173),outline=(255,197,93,245),width=3)
d.polygon([(197,244),(178,166),(239,207),(274,207),(336,166),(319,244),(304,289),(256,318),(208,289)],fill=(255,151,49,238),outline=(255,221,158,255),width=4)
d.polygon([(205,254),(256,284),(307,254),(289,296),(256,318),(222,296)],fill=(255,226,161,245))
d.polygon([(228,305),(285,305),(305,373),(283,409),(226,409),(207,373)],fill=(255,133,37,218),outline=(255,213,122,255),width=3)
d.line([(218,251),(240,260)],fill=(66,23,31,255),width=6);d.line([(294,251),(272,260)],fill=(66,23,31,255),width=6);d.ellipse((250,283,262,293),fill=(85,26,23,255))
halo=Image.new('RGBA',(S,S),(255,72,13,0));halo.putalpha(fox.getchannel('A').filter(ImageFilter.GaussianBlur(10)).point(lambda p:int(p*.55)));halo.alpha_composite(fox);halo.resize((256,256),Image.Resampling.LANCZOS).save(R/'textures/ritual/fox.png')
# pixel items, authored at 32 pixels
for name in ['cinzel','vinculo']:
 im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
 if name=='cinzel':
  d.line([(5,27),(25,7)],fill='#281b20',width=7);d.line([(5,26),(23,8)],fill='#74482d',width=5);d.line([(6,25),(23,8)],fill='#d7a15a',width=2);d.polygon([(21,5),(29,2),(26,10),(23,12),(19,8)],fill='#f2b25b',outline='#71321c');d.line([(22,7),(27,4)],fill='#fff1be',width=2)
 else:
  d.polygon([(16,2),(27,10),(26,23),(16,30),(5,23),(4,10)],fill='#442a2c',outline='#d39a52',width=2)
  d.polygon([(16,6),(23,12),(20,23),(16,26),(10,21),(9,12)],fill='#b64a20',outline='#ffb64e',width=2);d.line([(16,9),(16,22)],fill='#ffecaa',width=2);d.line([(16,9),(21,14)],fill='#ffecaa',width=2)
 im.save(R/'textures/item'/f'{name}.png')
 (R/'models/item'/f'{name}.json').write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'nymora_runas:item/'+name}},indent=2))
(R/'blockstates/ritual.json').write_text('{"variants":{"":{"model":"nymora_runas:block/ritual"}}}')
(R/'models/block/ritual.json').write_text('{"textures":{"particle":"minecraft:block/amethyst_block"},"elements":[]}')
for lang,items in {'pt_br':['Cinzel Rúnico','Marcador de Vínculo','Círculo Rúnico'],'en_us':['Runic Chisel','Binding Marker','Runic Circle']}.items():
 (R/f'lang/{lang}.json').write_text(json.dumps(dict(zip(['item.nymora_runas.cinzel','item.nymora_runas.vinculo','block.nymora_runas.ritual'],items)),ensure_ascii=False,indent=2))
preview=Image.new('RGBA',(512,512),(24,18,21,255));preview.alpha_composite(allimg);preview.convert('RGB').save(Path(__file__).resolve().parents[1]/'preview_circulo.png')
