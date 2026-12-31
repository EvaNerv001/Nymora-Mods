'''Reference preview of the actual GUI layout and sprite atlas, rendered outside Minecraft.'''
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
ROOT=Path(__file__).resolve().parents[1]
asset=ROOT/'src/main/resources/assets/nymora_events/textures/gui/tavern'
atlas=Image.open(asset/'demon_atlas.png'); bg=Image.open(asset/'tavern_backdrop.png')
fontpath='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
boldpath='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def font(n,b=False):return ImageFont.truetype(boldpath if b else fontpath,n)
def render(row=0,frame=0):
 # wide layout screenshot at 2x. All asset pixels match the shipped model.
 S=2; w,h=540*S,270*S
 im=Image.new('RGBA',(w,h),'#0e0b13');d=ImageDraw.Draw(im)
 def rect(b,c):d.rectangle(tuple(int(x*S) for x in b),fill=c)
 def txt(x,y,t,c='#f3e5ed',n=9,b=False,center=False):
  d.text((int(x*S),int(y*S)),t,fill=c,font=font(n*S,b),anchor='mt' if center else 'lt')
 def button(x,y,ww,hh,label,enabled=True,card=False):
  rect((x,y,x+ww-1,y+hh-1),'#59415d' if enabled else '#332a39')
  rect((x+1,y+1,x+ww-2,y+hh-2),'#3d2b47' if enabled else '#221d29')
  rect((x+1,y+1,x+ww-2,y+2),'#88618a' if enabled else '#42384a')
  txt(x+ww/2,y+(hh-9)/2,label,'#e1bc78' if card and enabled else '#e9dce9' if enabled else '#7e7488',9,center=True)
 x=28;y=23;left=x+142;pw=342;gold='#e1bc78';teal='#73d7cc';violet='#af6ae6';muted='#af9bae'
 for px,ww in ((x,136),(left,pw)):
  rect((px-2,y-2,px+ww+2,y+226),'#120c17')
  rect((px,y,px+ww-1,y+223),'#664063')
  rect((px+1,y+1,px+ww-2,y+222),'#201522')
  rect((px+2,y+2,px+ww-3,y+23),'#38233c')
  rect((px+3,y+24,px+ww-4,y+24),gold)
 txt(x+68,y+9,'A TABERNEIRA',gold,10,True,True)
 txt(left+pw/2,y+9,'TABERNA DA DEMÔNIA',gold,10,True,True)
 im.alpha_composite(bg.resize((256,320),Image.Resampling.NEAREST),((x+4)*S,(y+29)*S))
 sprite=atlas.crop((frame*128,row*128,(frame+1)*128,(row+1)*128)).resize((256,256),Image.Resampling.NEAREST)
 im.alpha_composite(sprite,((x+4)*S,(y+50)*S))
 rect((x+4,y+189,x+132,y+189),'#664063')
 txt(x+68,y+196,'Demônia',violet,9,True,True)
 mood=['À sua espera','Preparando jogada','Recebendo a taça','Oferecendo','Vencedora','Derrotada','Usando uma carta'][row]
 txt(x+68,y+209,mood,muted,8,False,True)
 for xx,label,amount,col in [(left+12,'VOCÊ',4,teal),(left+174,'DEMÔNIA',6,violet)]:
  txt(xx,y+31,label,col,9,True)
  txt(xx+132,y+31,f'{amount}/12')
  for i in range(12):rect((xx+i*13,y+43,xx+i*13+10,y+50),col if i<amount else '#493749')
 txt(left+pw/2,y+57,'Bandeja 2  •  9/28 taças  •  212s',muted,9,center=True)
 for i,(lab,color,cnt) in enumerate([('Orvalho · 0',teal,2),('Brasa · +2',gold,1),('Néctar · +4',violet,1)]):
  cx=left+12+(pw-24)/3*(i+.5);yy=y+70
  for a,b,c,e in [(-8,0,8,1),(-7,2,7,7),(-5,8,5,9),(-1,10,1,13),(-5,14,5,15)]:rect((cx+a,yy+b,cx+c,yy+e),color)
  txt(cx+11,yy+3,'×'+str(cnt))
  txt(cx,yy+19,lab,muted,9,center=True)
 txt(left+pw/2,y+103,'Sua vez · 24s' if row==0 else 'A Demônia está decidindo…',teal if row==0 else gold,10,True,True)
 txt(left+pw/2,y+116,'A Demônia recebeu Brasa violeta (+2 de maldição).', '#f3e5ed',9,center=True)
 txt(left+pw/2,y+137,'Escolha uma taça ou uma carta',muted,9,center=True)
 button(left+12,y+147,156,22,'Receber',row==0)
 button(left+174,y+147,156,22,'Oferecer',row==0)
 for i,label in enumerate(['Olho','Selo','Ruptura (usada)']):button(left+12+i*108,y+175,102,20,label,row==0 and i!=2,True)
 button(left+12,y+201,156,18,'Fechar')
 button(left+174,y+201,156,18,'Desistir')
 return im.convert('RGB')
render().save(ROOT/'art/preview_taberna.png')
# Loop actual sprites, no artificial movement.
frames=[render(row,i) for row in [0,1,2,3,6,4,5] for i in range(8)]
frames[0].save(ROOT/'art/preview_animada.gif',save_all=True,append_images=frames[1:],duration=150,loop=0,optimize=True)
