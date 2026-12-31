import java.awt.*;import java.awt.image.*;import javax.imageio.*;import java.io.*;import java.nio.file.*;
class Studies{
static Graphics2D g;static int p=0xe9dfc9,r=0xa53632,b=0x39231d,l=0x986342,gold=0xd8b36a,k=0x1b1417;
static void c(int a){g.setColor(new Color(a));}
static void f(int a,int x,int y,int w,int h){c(a);g.fillRect(x,y,w,h);}
static void d(int a,int x,int y,int z){c(a);g.fillOval(x-z,y-z,z*2+1,z*2+1);}
static void q(int a,int x,int y,int z){c(a);g.fillPolygon(new int[]{x-z,x,x+z,x},new int[]{y,y-z,y,y+z},4);}
static void poly(int a,int... t){Polygon po=new Polygon();for(int i=0;i<t.length;i+=2)po.addPoint(t[i],t[i+1]);c(a);g.fill(po);}
public static void main(String[]a)throws Exception{
var lines=Files.readAllLines(Path.of("build/runes.txt"));
var sheet=new BufferedImage(960,1160,1);var h1=sheet.createGraphics();h1.setColor(Color.GRAY);h1.fillRect(0,0,960,1160);int m=0;
for(var path:Files.walk(Path.of("src/main/resources/assets/nymora_runas/textures")).filter(f->f.toString().endsWith(".png")).sorted().toList()){var img=ImageIO.read(path.toFile());double scale=92./Math.max(img.getWidth(),img.getHeight());h1.drawImage(img,m%10*96,m/10*96,(int)(img.getWidth()*scale),(int)(img.getHeight()*scale),null);m++;}
for(String name:new String[]{"Estudo","Escrita","Resposta","Passagem"})h1.drawImage(ImageIO.read(new File("previews/jogo/"+name+".png")),m%2*480,768+(m++%4/2)*190,340,190,null);
ImageIO.write(sheet,"png",new File("previews/v06/concepts/audit.png"));
var o=new BufferedImage(510,486,1);g=o.createGraphics();for(int i=0;i<3;i++){
f(i==1?0xb89d77:0x353034,0,0,510,161);
int ink=i==1?0x801f24:p,accent=i==2?r:i==1?0x511a20:0xbcb29b;
g.translate(81,80);c(ink);
for(int rad:new int[]{72,53,36})g.drawOval(-rad,-rad,2*rad,2*rad);
if(i!=0)g.drawOval(-69,-69,138,138);
for(int j=0;j<2;j++){
String word=lines.get(j);
for(int h=0;h<word.length();h++){
var save=g.getTransform();g.rotate(Math.PI*2*h/word.length());g.translate(-4,-67+j*18);g.scale(.36,.36);g.setStroke(new BasicStroke(3));
for(String s:lines)if(s.startsWith(word.charAt(h)+" ")){
String[] t=s.split(" ");if(t[1].equals("dot"))d(ink,Integer.parseInt(t[2]),Integer.parseInt(t[3]),3);
else for(int n=2;n+3<t.length;n+=2)g.drawLine(Integer.parseInt(t[n]),Integer.parseInt(t[n+1]),Integer.parseInt(t[n+2]),Integer.parseInt(t[n+3]));}
g.setTransform(save);g.setStroke(new BasicStroke(1));}}
for(int j=0;j<4;j++){q(accent,0,-72,i+3);q(i==2?gold:ink,0,-72,2);g.rotate(Math.PI/2);}
for(int j=0;j<2;j++){c(ink);g.drawRect(-22,-22,44,44);if(i==1)g.drawRect(-19,-19,38,38);g.rotate(Math.PI/4);}g.rotate(-Math.PI/2);
q(accent,0,0,10);q(i==2?gold:ink,0,0,5);q(accent,0,0,2);
poly(p,-8,62,0,67,8,62,6,74,0,78,-6,74);f(r,-5,70,4,2);f(r,2,70,4,2);g.translate(-81,-80);
g.translate(166,22);
int w=62+i*4,h=i==1?83:102;
f(k,0,0,w*2+12,h+10);f(i==1?r:b,1,1,w*2+10,h+7);
for(int j=0;j<2;j++){int x=5+j*(w+1);f(0xb99a6d,x,7,w,h);f(0xead3a7,x,4,w,h);f(l,x+8,13,w-15,1);f(r,x+14,9,w-27,2);for(int v=0;v<6;v++)f(b,x+8,h-35+v*5,w-18-v%3*5,1);q(i==0?l:r,x+w/2,h/2-6,i==1?9:15);q(0xead3a7,x+w/2,h/2-6,7);if(i==2){q(b,x+w/2,h/2-6,3);f(gold,w+3,10+40*j,5,3);}}
if(i==1)f(r,0,0,8,h+8);else f(r,w*2-6,-3,6,23);
g.translate(176,16);var orig=g.getTransform();g.rotate((i-1)*.25,21,29);
f(k,0,0,43,58);f(p,4,45,37,10);f(i==1?r:b,0,0,44,50);f(l,3,0,5,50);f(r,13,48,5,14);q(gold,25,24,10);q(b,25,24,7);if(i==2){f(gold,36,21,10,7);q(gold,25,24,3);for(int y:new int[]{0,44})f(gold,37,y,7,6);}
g.setTransform(orig);g.translate(60,0);
poly(k,0,51,40,11,45,16,5,56);poly(l,1,51,40,12,42,14,3,53);q(gold,38,16,6);q(r,31,23,i+3);
if(i==1){f(r,25,20,5,20);f(gold,26,35,3,4);poly(p,38,10,45,1,54,3,46,16);}else if(i==0)poly(p,39,11,41,5,54,0,49,14,44,16);else {poly(p,39,11,40,4,47,4,53,-3,54,8,44,16);f(l,43,8,2,4);}q(i==1?r:b,51,3,3);
g.translate(51,40);d(gold,19,1,6);d(k,19,1,4);d(k,19,22,21);d(l,19,21,20);d(gold,19,20,19);d(b,19,20,16);if(i==1){f(b,-5,17,48,6);q(r,19,20,15);}if(i==2){q(gold,19,20,18);q(k,19,20,14);}poly(r,12,28,17,18,28,9,21,23);d(gold,19,20,i+3);d(p,18,19,2);
g.translate(-453,84);g.setTransform(java.awt.geom.AffineTransform.getTranslateInstance(0,(i+1)*162));}
var out=new BufferedImage(1020,972,1);out.createGraphics().drawImage(o,0,0,1020,972,null);ImageIO.write(out,"png",new File("previews/v06/concepts/02_circle_concepts.png"));
}}
