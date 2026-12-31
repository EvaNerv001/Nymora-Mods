import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

class Art06 {
 static String base="src/main/resources/assets/nymora_runas/textures/",pre="previews/v06/";
 static BufferedImage im;
 static Graphics2D g;
 static String keys="#abcdGHIfprtRwW";
 static int[] colors={0x28171c,0x472424,0x66352a,0x905437,0xb47c4b,0x77502e,0xc58b45,0xf5ce78,0xb99a6d,0xf6e3b9,0x721e28,0xb83830,0xee7041,0xffb532,0xfff7d1};
 static void start(int w,int h){
  if(g!=null)g.dispose(); im=new BufferedImage(w,h,2);g=im.createGraphics();
 }
 static void rect(int x,int y,int w,int h,int c){g.setColor(new Color(c));g.fillRect(x,y,w,h);}
 static void stamp(int x,int y,String... rows){
  for(String row:rows){
   for(int i=0;i<row.length();i++){int k=keys.indexOf(row.charAt(i));if(k>=0)rect(x+i,y,1,1,colors[k]);}
   y++;
  }
 }
 static void out(String path)throws Exception{ImageIO.write(im,"png",new File(path+".png"));}
 static void save(String name)throws Exception{out(base+name);}
 static BufferedImage read(String name)throws Exception{return ImageIO.read(new File(base+name+".png"));}
 static void enlarge(BufferedImage b,int x,int y,int n){g.drawImage(b,x,y,b.getWidth()*n,b.getHeight()*n,null);}
 static void mainSheet()throws Exception{
  String[] ids={"grimorio","cinzel","vinculo"};
  start(1650,590);rect(0,0,1650,590,0x25212a);g.setFont(new Font("Monospaced",1,18));g.setColor(new Color(0xe9cf9a));
  try(var z=new ZipFile("checkpoint-v05.zip")){
   int x=85;
   for(int n:new int[]{1,4,8}){
    g.drawString(n+"x",x,26);
    for(String id:ids){
     String a="item/"+id;var old=ImageIO.read(z.getInputStream(z.getEntry(base+a+".png")));
     enlarge(old,x,163-16*n,n);enlarge(read(a),x,445-16*n,n);
     x+=32*n+30;
    }
   }
   g.drawString("V0.5",10,163);g.drawString("V0.6",10,445);
  }
  out(pre+"comparisons/01_items_before_after");
 }
 static void items()throws Exception{
  start(32,32);stamp(2,2,
  ".......#####",
  "......#cdcbb####",
  ".....#cdcbaccbbc####",
  ".....#dcaabbbbbccccc####",
  ".....#IHGabbbbbbbbbcIHHH##",
  "....#HHG#abbbaaabbbbHIHGG#",
  "....#ccb#abaaaaaaabbGHIG#",
  "....#dca#abaaaaHaaaabbb#",
  "...#cdca#baaaaHIHaaaaab#",
  "...#ccb#baaaaHaGaHaaaab#",
  "...#dcb#baaaHarrraHaaab#",
  "..#cdca#baaHarRItraHG####",
  "..#IHG#baaGaaaRtraa#HIHHG#",
  "..#HHG#baaaGaaaraaa#HGHHG#",
  ".#ccb#baaaaaGaaHaaa#GGGG#",
  ".#dca#baaaaaaHHaaaaaa#",
  ".#cca#baaaaaaaGaaaaaa#",
  "#cdca#abaaaaaaaaaaaa#",
  "#cdc#baabbaaaaaaaHIH#",
  "#bb#bbaaaaabbaaaaGHH#",
  "#aa####trbaaaaabbGHG#",
  "#afppp#Rt####aaaaa##",
  "#bfppf#Rtpppp#######",
  ".##fffftrpppppppfp#",
  "...####trffffffpf##",
  "......#tr#########",
  "......#t#....####",
  ".......#");save("item/grimorio");
  start(32,32);stamp(2,2,
  ".........................###",
  ".......................#rRt#",
  "....................###tRRr#",
  "..................##pWWWRt#",
  ".................#pWWpppRr#",
  "................#pWWpppft#",
  "...............#GpWpppff#",
  "..............#IHGpppf##",
  ".............#aIHGf###",
  "............#tTaIHG#".replace('T','R'),
  "...........#RtttaG#",
  "..........#c#Rttt#",
  ".........#dcbrtr#",
  "........#dcb#rr#",
  ".......#dcb##r#",
  "......#dcb#.#r#",
  ".....#ccb#..#t#",
  "....#ccb#..#rt#",
  "...#ccb#...#t#",
  "..#IHb#....#r#",
  ".#cIH#......#",
  "#dcG#",
  "#Gb#",
  ".##");g.translate(0,0);save("item/cinzel");
  start(32,32);stamp(2,2,
  "...........######",
  "..........#IHHHHG#",
  ".........#IH####HG#",
  ".........#HG#..#HG#",
  ".........#GG####GG#",
  ".......####GIHHG####",
  ".....##IHHHGGHHGGHHH##",
  "....#IIHGG#aaIIaa#GGHH#",
  "...#IHGaabbaaHHaaaabbGH#",
  "..#IHGaaacaaaGGaaaaRtGGH#",
  "..#HGaaaacaabbbbaaRtrbaG#",
  ".#IHbaacaaaabbbbaRttaaaGH#",
  ".#HGaaaaaab####rRttaaaaaG#",
  ".#HGaaabb#IHHHHG#raaaaaaG#",
  "#GH#aaaab#IWwwIHG#aaaaaa#H#",
  "#IHGHGaaa#HwWWwHG#aaaGGHHI#",
  "#GH#aaaaa#HwWwwHG#aaaaaa#G#",
  ".#HGaaaaa#GHwwHG#aaaaaaaG#",
  ".#HGaaaaaaf#GGG#baaaaaaaG#",
  ".#HHbaaaffpffaaabaaaaaaGH#",
  "..#HGaaafffaaGaaaaaaaabG#",
  "..#GHGaffaaaaHaaacaaabHG#",
  "...#GHHGaaaaaHHaaaaaGHH#",
  "....#GGHHGGaaIIaaGGHHG#",
  ".....##GHHHHGHHGHHHG##",
  ".......#GGGGGHHGGGG#",
  "........##########");save("item/vinculo");
 }
 static void glyphs()throws Exception{
  for(int i=0;i<6;i++)for(int j=0;j<2;j++){
   start(16,16);int c=j==0?0x882b25:0xffdd8d;
   g.setColor(new Color(c));g.setStroke(new BasicStroke(2,0,0));
   switch(i){
    case 0->{path(4,14,8,3,12,14);rect(7,9,2,2,c);}
    case 1->{path(8,1,14,8,8,15,2,8,8,1);rect(7,7,2,2,c);}
    case 2->{path(1,5,6,5,10,11,15,11);path(1,11,6,11,10,5,15,5);}
    case 3->{path(6,3,2,8,6,13);path(10,3,14,8,10,13);rect(7,7,2,2,c);}
    case 4->{path(3,2,8,7,13,2);path(8,7,8,14);path(4,10,8,14,12,10);}
    case 5->{path(3,3,13,3,13,13,3,13,3,3);path(1,8,15,8);rect(7,5,2,6,c);}
   }
   save("codex/"+(j==0?"r":"l")+i);
  }
 }
 static void path(int... q){var p=new java.awt.geom.Path2D.Double();p.moveTo(q[0],q[1]);for(int i=2;i<q.length;i+=2)p.lineTo(q[i],q[i+1]);g.draw(p);}
 static void corner(){
  stamp(0,0,
   "..######################",
   ".#IIIIIIHHHHHHHHHHHHHHG#",
   "#IHHGGGGGGGGGGGGGHHHG##",
   "#IHGaaaaaGGGGGHaG###",
   "#IHGaHIIIHHHHG###",
   "#IHGaIHGHGGG#",
   "#HHGaIH#HG#",
   "#HHGaIHHG#",
   "#HHGaHHG#",
   "#HHGGGG#",
   "#HHGGG#",
   "#HHGGG#",
   "#HHGG#",
   "#HHGG#",
   "#HHG#",
   "#HHG#",
   "#HHG#",
   "#HHG#",
   "#HHG#",
   "#HHG#",
   "#HG#",
   "#HG#",
   "#G#",
   ".#");
 }
 static void leather(int width){
  rect(2,2,width-4,256,0x26161a);
  rect(3,4,width-6,251,0x704333);
  rect(4,5,width-8,247,0x986342);
  rect(5,7,width-10,245,0x442820);
  for(int i=0;i<4;i++){
   var m=g.getTransform();g.translate(i%2*(width-1),i/2*259);g.scale(1-i%2*2,1-i/2*2);
   corner();g.setTransform(m);
  }
 }
 static void book()throws Exception{
  start(210,260);leather(210);
  rect(9,9,18,242,0x6a3c2c);rect(11,10,2,239,0x945238);rect(25,10,2,239,0x2d1919);
  for(int y:new int[]{27,52,195,220}){
    rect(7,y,22,11,0x251515);rect(7,y,20,8,0x976441);rect(8,y+1,17,4,0x703c29);
  }
  for(int y=21;y<243;y+=5)for(int x:new int[]{34,191})rect(x,y,1,3,0xa46540);
  for(int x=35;x<191;x+=5)for(int y:new int[]{18,242})rect(x,y,3,1,0xa46540);
  for(int i=0;i<4;i++){
   var m=g.getTransform();g.translate(113,130);g.rotate(i*PI/2);
   stamp(-5,-61,".....H","....HIH","...HGIHH","..GHIHIHG",".GGHIHIHGG","...GGHGG","....GHG",".....G");
   for(int k=0;k<44;k++){rect(k,-44+k,2,2,0xbb8545);rect(k,-48+k,1,1,0x895431);}
   for(int k=0;k<25;k++)rect(k,-25+k,2,3,0x952c23);
   g.setTransform(m);
  }
  stamp(105,118,".......I","......IHI","......HHH","......GHG",".....GGHGG","....GHGHGHG","...GHaaHaGHG","..GHaaarraaHG",".GHaaarttraaHG","GHaaartIRtraaHG",".GHaatIWItaaHG","..GHartItRaHG","...GHarttaHG","....GHaraHG",".....GHaHG","......GHG",".......G",".......G",".......H","......HIH",".......G");
  rect(174,118,36,24,0x27151a);rect(176,120,33,19,0x895539);rect(177,121,31,15,0x5f3026);
  stamp(178,122,".###########","#IIHHHHHHHHG#","#IHGGGGGGGHG#","#IGaaaaaaaGG#","#IGaaGHHaaGG#","#IGaGHIIHaGG#","#IGaGHGGHaGG#","#IGaaGGGaaGG#","#IGaaaaaaaGG#","#IHGGGGGGGHG#","#HHHHHHHHHGG#",".###########");
  save("gui/cover");out(pre+"final/05_grimoire_closed");
  start(12,32);rect(0,0,12,26,0x591822);rect(1,1,10,25,0xa4312a);rect(2,2,1,24,0xd25136);
  stamp(0,20,"rtRttHHttttr","rtRtHIIHtttr","rtRttHHttttr","rtRttttttttr","rtRttttttttr","rtRttttttttr","rtRttttttttr","rtRttrrttttr","rtRtr..rtttr","rtRr....rttr","rtr......rtr","rr........rr");save("gui/ribbon");
  start(420,260);leather(420);
  for(int i=0;i<2;i++){
   var m=g.getTransform();g.translate(419*i,0);g.scale(1-2*i,1);
   rect(10,12,201,238,0x301817);rect(11,10,200,238,0xad8254);
   for(int k=0;k<3;k++){
    rect(12+k,11-k,195,235-k,0xebd29c);
    rect(13+k,11-k,194,234-k,0xbf9663);
   }
   for(int x=15;x<=210;x++){
    int y=8+(x<20?20-x:x>170?(x-170)/9:0),bottom=239+(x<31?31-x:0)/5+(x>151?(x-151)/9:0);
    int c=x<19?0xd7b381:x<23?0xe7ce9e:x<176?0xf0dfb8:x<191?0xead5ac:x<199?0xe0c298:x<204?0xcba575:x<207?0xab784f:0x744329;
    rect(x,y,1,bottom-y,c);rect(x,y,1,1,0xffedc4);rect(x,bottom,1,1,0xa2774a);
   }
   for(int y:new int[]{36,105,153,181,211})stamp(15,y,"fff","ff","f","fffffp","ff","f");
   for(int x:new int[]{46,112,174})stamp(x,8,".fffff..ff","....ff");
   stamp(17,222,"....f","...fff",".fff..f","ff..f","fff","fff","f");
   stamp(18,11,"pppppfffffffffff","ppffffff","pffff","fff","fff","ff","ff","ff","f","f","f");
   g.setTransform(m);
  }
  rect(209,12,2,235,0x502712);
  for(int y:new int[]{26,37,98,109,154,165,222,233})stamp(202,y,".a...........aa","aGfffppppppppGaa","aHIIfffpppffIGaa",".aGGGGGGGGGGGaa");
  save("gui/folio");
  for(int i=0;i<6;i++){
   int x=i<3?42:244,y=39+i%3*65;
   enlarge(read("codex/r"+i),x,y,3);
   for(int k=0;k<4;k++)rect(x+56,y+6+k*9,54+(i*17+k*21)%37,3,0x8d5237);
  }
  var tmp=im;start(352,196);g.drawImage(tmp,0,0,352,196,null);save("codex/floating");
 }
 static int n,white=0xf3ead5,red=0xb6342e,gold=0xeeb561;
 static void layer(){ start(n,n);g.translate(n/2,n/2);g.scale(n/512.,n/512.);}
 static void pen(int c,float width){g.setColor(new Color(c));g.setStroke(new BasicStroke(width,1,1));}
 static void ring(int r){g.drawOval(-r,-r,2*r,2*r);}
 static void record(String id,boolean emit)throws Exception{
  if(!emit){
   var b=im;start(n,n);
   for(int y=1;y<n-1;y++)for(int x=1;x<n-1;x++){
    if(b.getRGB(x,y)!=0){im.setRGB(x,y,b.getRGB(x,y));continue;}
    if(b.getRGB(x,y-1)!=0||b.getRGB(x-1,y)!=0)im.setRGB(x,y,0x9045221c);
   }
  }
  if(n==256)save("ritual/"+id);
 }
 static BufferedImage circle(int size)throws Exception {
  n=size;
  var canvas=new BufferedImage(n,n,2);var target=canvas.createGraphics();
  layer();pen(white,5);ring(224);pen(white,2);ring(234);
  for(int k=0;k<4;k++){
   for(int t=-1;t<=1;t+=2){var m=g.getTransform();g.scale(t,1);
    pen(white,4);path(25,-222,39,-211,63,-215);path(28,-233,38,-241,48,-229);g.setTransform(m);}
   if(k!=2){
    stampCardinal();
   }
   g.rotate(PI/2);
  }
  record("rim",false);target.drawImage(im,0,0,null);
  layer();pen(white,4);ring(158);ring(108);pen(white,2);ring(165);
  record("bond",false);target.drawImage(im,0,0,null);
  var lines=Files.readAllLines(Path.of("build/runes.txt"));
  for(int j=0;j<2;j++)for(int lit=0;lit<2;lit++){
   layer();String[] words=lines.get(j).split(" ");
   double unit=2*PI/(String.join("",words).length()+1.1*words.length),off=0;
   for(String word:words){
    for(char ch:word.toCharArray()){
     var m=g.getTransform();g.rotate((off+.55)*unit);g.translate(0,j==0?-192:-131);
     double z=j==0?1.04:.93;g.scale(z,z);g.translate(-12,-16);
     pen(lit==0?white:0xffe4a0,j==0?4.1f:3.9f);
     for(String l:lines.subList(2,lines.size())){
      if(l.charAt(0)!=ch)continue;
      String[] v=l.split(" ");
      if(v[1].equals("line")){
       int[] q=new int[v.length-2];for(int i=0;i<q.length;i++)q[i]=Integer.parseInt(v[i+2]);path(q);
      }else{
       double r=Double.parseDouble(v[4]);
       var dot=new java.awt.geom.Ellipse2D.Double(Double.parseDouble(v[2])-r,Double.parseDouble(v[3])-r,2*r,2*r);
       if(v[1].equals("dot"))g.fill(dot);else g.draw(dot);
      }
     }g.setTransform(m);off++;
    }
    off+=1.1;
   }
   record((lit==0?"red_circle_":"lit_")+(j==0?"outer_runes":"inner_runes"),lit!=0);if(lit==0)target.drawImage(im,0,0,null);
  }
  for(int lit=0;lit<=1;lit++){
   layer();for(int k=0;k<4;k++){
    pen(lit==0?white:0xfff2d5,5);path(-59,-59,19,-59);path(33,-59,59,-59,59,-42);
    path(-86,0,-54,-32);path(-42,-44,0,-86,46,-40);path(56,-30,86,0);
    pen(lit==0?white:gold,3);path(-15,-49,15,-49);path(-9,-49,0,-41,9,-49);
    g.rotate(PI/2);
   }
   record(lit==0?"red_circle_core":"lit_core",lit==1);if(lit==0)target.drawImage(im,0,0,null);
  }
  layer();for(int i=0;i<6;i++){
   g.setColor(new Color(0x81272a));g.fillOval(-15,-109,30,30);pen(gold,3);g.drawOval(-15,-109,30,30);g.rotate(PI/3);
  }
  record("nodes",false);target.drawImage(im,0,0,null);
  layer();for(int i=0;i<4;i++){
   pen(gold,4);path(0,-38,0,-25);path(-22,-22,-35,-35);g.rotate(PI/2);
  }
  record("flow",false);target.drawImage(im,0,0,null);
  layer();g.setColor(new Color(red));g.fillPolygon(new int[]{0,33,0,-33},new int[]{-33,0,33,0},4);pen(gold,4);path(0,-21,21,0,0,21,-21,0,0,-21);pen(white,6);path(0,-6,6,0,0,6,-6,0,0,-6);
  record("crest",false);target.drawImage(im,0,0,null);
  layer();g.translate(0,225);g.scale(2,2);
  stamp(-14,-14,
  ".p........................p",
  ".pp......................pp",
  ".ppp....................ppp",
  ".ptpp..................pptp",
  ".ptrpp................pprtp",
  ".ptrrpppppppppppppppppprrtp",
  ".ptrrpppWWWppptpppWWWpprrtp",
  ".pprppWWWpppptttppppWWWpprpp",
  "..pppWWWppppttIttppppWWWppp",
  "..ppWWWpppppptttppppppWWppp",
  "..ppWWpttppppptpppppttpWppp",
  ".ppWWpptttpptppptpptttppWWpp",
  ".ppWpppppttpppppppttpppppWpp",
  ".ppWpaaaaappppppppaaaaappppp",
  "..ppppaIIaaaaappaIIaaappppp",
  "...pptpppaaappppaaapppptpp",
  "....pttpppppppppppppppttp",
  ".....ppttpppppppppppttpp",
  "......ppppppaaaaapppppp",
  "........fppppaaappppf",
  ".........ffpppppppff",
  "...........ffpppff",
  ".............fff");
  record("circle_mask",false);target.drawImage(im,0,0,null);target.dispose();return canvas;
 }
 static void stampCardinal(){
  var m=g.getTransform();g.translate(0,-225);g.scale(3,3);stamp(-6,-7,
   "......p",".....ppp","....ppppp","...pptttpp","..pptttttpp",".pptttItttpp","pptttIIItttpp",".pptttItttpp","..pptttttpp","...pptttpp","....ppppp",".....ppp","......p");g.setTransform(m);
 }

 static final int chalk=0xe9dfc9,ivory=0xf4e8d1,ochre=0xbc965e,carmine=0x87382d;
 static void plate(){start(256,256);g.translate(128,128);}
 static void cut(int c,float w,int... points){
  g.setColor(new Color(c));g.setStroke(new BasicStroke(w,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER));path(points);
 }
 static void ancestral()throws Exception{
  n=256;
  plate();pen(chalk,3);ring(112);
  for(int k=0;k<4;k++){
   for(int d:new int[]{-1,1}){
    g.scale(d,1);
    cut(ivory,2,6,-116,17,-116,24,-109);
    cut(ochre,2,10,-108,16,-108,20,-111);
    cut(ochre,2,31,-108,39,-104,45,-104,51,-98);
    g.scale(d,1);
   }
   rect(-6,-114,13,5,0x87382d);
   cut(ivory,2,0,-121,8,-113,0,-105,-8,-113,0,-121);
   cut(ochre,2,-4,-113,0,-117,4,-113,0,-109,-4,-113);
   rect(-1,-114,3,3,ivory);
   g.rotate(PI/2);
  }
  record("rim",false);
  plate();pen(chalk,2);ring(80);
  for(int k=0;k<8;k++){
   cut(ochre,2,-9,-80,-5,-84,5,-84,9,-80);
   rect(-1,-82,3,4,carmine);
   g.rotate(PI/4);
  }
  for(int k=0;k<6;k++){
   pen(chalk,2);g.drawArc(-54,-54,108,108,39,42);
   g.rotate(PI/3);
  }
  record("bond",false);
  var lines=Files.readAllLines(Path.of("build/runes.txt"));
  for(int j=0;j<2;j++)for(int lit=0;lit<2;lit++){
   layer();String[] words=lines.get(j).split(" ");
   double unit=2*PI/(String.join("",words).length()+1.22*words.length),off=0;
   for(String word:words){
    for(char ch:word.toCharArray()){
     var m=g.getTransform();g.rotate((off+1.11)*unit);g.translate(0,j==0?-191:-133);
     double z=j==0?1.06:.94;g.scale(z,z);g.translate(-12,-16);
     pen(lit==0?ivory:0xffe4a0,j==0?3.8f:4.15f);
     for(String l:lines.subList(2,lines.size())){
      if(l.charAt(0)!=ch)continue;
      String[] v=l.split(" ");
      if(v[1].equals("line")){
       int[] q=new int[v.length-2];for(int i=0;i<q.length;i++)q[i]=Integer.parseInt(v[i+2]);path(q);
      }else{
       double r=Double.parseDouble(v[4]);
       var dot=new java.awt.geom.Ellipse2D.Double(Double.parseDouble(v[2])-r,Double.parseDouble(v[3])-r,2*r,2*r);
       if(v[1].equals("dot"))g.fill(dot);else g.draw(dot);
      }
     }g.setTransform(m);off++;
    }
    off+=1.22;
   }
   record((lit==0?"red_circle_":"lit_")+(j==0?"outer_runes":"inner_runes"),lit!=0);
  }

  for(int lit=0;lit<2;lit++){
   plate();int main=lit==0?ivory:0xfff2d5,other=lit==0?chalk:0xffe4a0;
   for(int k=0;k<4;k++){
    // Alternating gaps at the eight crossings.
    cut(main,3,-27,-27,6,-27);
    cut(main,3,14,-27,27,-27);
    cut(other,3,0,-37,23,-14);
    cut(other,3,31,-6,37,0);
    cut(main,2,-18,-22,-22,-22,-22,-18);
    cut(other,2,-6,-22,0,-16,6,-22);
    g.rotate(PI/2);
   }
   record(lit==0?"red_circle_core":"lit_core",lit==1);
  }
  plate();
  for(int k=0;k<6;k++){
   cut(chalk,2,-9,-53,-5,-53,-1,-57,1,-57,5,-53,9,-53);
   cut(ivory,2,-7,-52,-7,-44,-3,-40,3,-40,7,-44,7,-52);
   cut(ochre,2,-4,-53,4,-53);
   cut(ochre,2,0,-40,0,k%3==0?-36:-30);
   rect(-1,-55,3,3,carmine);
   g.rotate(PI/3);
  }
  record("nodes",false);
  plate();
  for(int k=0;k<4;k++){
   cut(ochre,2,0,-27,0,-16);
   cut(chalk,2,-19,-19,-11,-11,-6,-11);
   rect(-2,-25,5,3,carmine);
   g.rotate(PI/2);
  }
  record("flow",false);
  plate();
  for(int k=0;k<4;k++){
   cut(ivory,2,-10,-5,0,-15,10,-5);
   cut(ochre,2,0,-10,10,0);
   rect(-1,-15,3,4,carmine);
   cut(chalk,2,0,-5,5,0);
   g.rotate(PI/2);
  }
  rect(-1,-1,3,3,ivory);
  record("crest",false);
  plate();save("ritual/circle_mask");
 }
 public static void main(String[] args)throws Exception {
  if(args.length==1&&args[0].equals("circle")){ancestral();return;}
  items();glyphs();book();mainSheet();
  var a=circle(128);var b=circle(192);var c=circle(256);
  start(256,256);
  for(int y=0;y<256;y++)for(int x=0;x<256;x++){
   int v=c.getRGB(x,y);
   if((v>>>24)==255)im.setRGB(x,y,(v&255)>165?0xff653329:v);
   else if((v>>>24)>0)im.setRGB(x,y,0xa78c4c2f);
  }
  save("gui/diagram");
  start(624,280);rect(0,0,624,280,0x443b3b);
  enlarge(a,8,72,1);enlarge(b,148,40,1);enlarge(c,352,8,1);
  out(pre+"comparisons/scales");
  start(512,512);rect(0,0,512,512,0x443b3b);enlarge(c,0,0,2);out(pre+"final/03_circle_final");
  start(1320,292);int[] palette={0x638347,0x878380,0xa17349,0xdfcd9d,0x454448};
  String[] names={"Grama","Pedra","Madeira","Areia","Ardosia"};
  for(int k=0;k<5;k++){
   int x=k*264;
   for(int y=0;y<264;y+=8)for(int u=0;u<264;u+=8)rect(x+u,y,8,8,palette[k]+(int)((sin(u*4+y*5)+cos(y*7+u))*4)*0x010101);
   enlarge(c,x+4,4,1);rect(x,264,264,28,0x2a2222);g.setColor(Color.WHITE);g.drawString(names[k]+" / mockup",x+68,282);
  }
  out(pre+"comparisons/04_circle_surface_comparison");
  ancestral();
 }
}
