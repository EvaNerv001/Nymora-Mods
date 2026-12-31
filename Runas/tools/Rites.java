import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import java.util.Random;
class Rites {
 static String dir="src/main/resources/assets/nymora_runas/textures/";
 static BufferedImage im;
 static Graphics2D g;
 static void begin(int w,int h){im=new BufferedImage(w,h,2);g=im.createGraphics();}
 static void save(String s)throws Exception{g.dispose();ImageIO.write(im,"png",new File(dir+s+".png"));}
 static void col(int c){g.setColor(new Color(c));}
 static void box(int x,int y,int w,int h,int c){col(c);g.fillRect(x,y,w,h);}
 static void line(int c,int w,int... p){
    col(c);g.setStroke(new BasicStroke(w,0,0));
    for(int i=2;i<p.length;i+=2)g.drawLine(p[i-2],p[i-1],p[i],p[i+1]);
 }
 static void ring(int r,int c,int w){col(c);g.setStroke(new BasicStroke(w));g.drawOval(256-r,256-r,r*2,r*2);}
 static void diamond(int x,int y,int r,int c){line(c,3,x,y-r,x+r,y,x,y+r,x-r,y,x,y-r);}
 static int dark=0x78182b,red=0xd7352a,gold=0xffb446,white=0xffebbb;
 static void glyph(int n,int c){
    switch(n){
     case 0 -> {line(c,2,4,13,8,3,12,13);box(7,9,2,2,c);}
     case 1 -> {line(c,2,8,1,14,8,8,15,2,8,8,1);box(7,7,2,2,c);}
     case 2 -> {line(c,2,1,5,6,5,10,11,15,11);line(c,2,1,11,6,11,10,5,15,5);}
     case 3 -> {line(c,2,6,3,2,8,6,13);line(c,2,10,3,14,8,10,13);box(7,7,2,2,c);}
     case 4 -> {line(c,2,3,2,8,7,13,2);line(c,2,8,7,8,14);line(c,2,4,10,8,14,12,10);}
     case 5 -> {line(c,2,3,3,13,3,13,13,3,13,3,3);line(c,2,1,8,15,8);box(7,5,2,6,c);}
    }
 }
 static void cover(int x,int width){
    box(x,3,width,190,0x27141c);box(x+2,5,width-4,186,0x773928);
    box(x+4,7,width-8,182,0x472224);
    for(int i=6;i<width-8;i+=4)for(int y:new int[]{10,185})box(x+i,y,2,1,0xd79753);
    for(int i=0;i<16;i++)for(int a:new int[]{x+2,x+width-18+i})
        for(int b:new int[]{5+i,190-i})box(a,b,16-i,1,i==0?0xfade89:0xb37937);
 }
 public static void main(String[] args)throws Exception{
    new File(dir+"codex").mkdirs();
    for(int i=0;i<6;i++){
        begin(16,16);glyph(i,0x84212a);save("codex/r"+i);
        begin(16,16);glyph(i,0xffcd71);save("codex/l"+i);
    }
    begin(168,196);cover(0,168);
    for(int i=0;i<3;i++){col(i==0?0xc38440:0x9b5230);g.drawOval(30+i*4,43+i*4,108-8*i,108-8*i);}
    g.drawImage(ImageIO.read(new File(dir+"ritual/circle_mask.png")),52,65,116,129,232,459,280,507,null);
    box(130,7,9,42,0x96212a);box(131,7,1,40,0xf79353);save("codex/cover");
    begin(352,196);cover(0,352);
    Random rand=new Random(127);
    for(int a:new int[]{8,177}){
     box(a,10,167,177,0x99633e);box(a,8,167,176,0xd2a466);box(a+2,9,163,173,0xe6ca8a);
     box(a+4,11,159,169,0xefdaaa);
     for(int i=0;i<380;i++)box(a+6+rand.nextInt(149),12+rand.nextInt(165),1+rand.nextInt(5),1,0xe9d19c);
     for(int i=0;i<35;i++)box(a+rand.nextInt(164),i%2==0?8:181,2,2,0xbd8750);
     for(int i=0;i<6;i++)box(a+12+i*3,164+rand.nextInt(9),1+rand.nextInt(3),1+rand.nextInt(3),0x99754c);
     line(0xad7343,1,a+10,32,a+154,32);
    }
    for(int i=0;i<6;i++)for(int x:new int[]{174-i,177+i})box(x,10,1,172,0x996236+i*0x0c100d);
    for(int y=17;y<180;y+=13){box(172,y,8,2,0x75432c);box(173,y,6,1,0xffdf9b);}
    for(int x:new int[]{29,308}){box(x,0,10,23,dark);box(x+2,0,5,21,red);}
    save("codex/open");
    begin(352,196);g.drawImage(ImageIO.read(new File(dir+"codex/open.png")),0,0,null);
    for(int i=0;i<6;i++){
        int x=i<3?27:201,y=45+i%3*43;
        g.drawImage(ImageIO.read(new File(dir+"codex/r"+i+".png")),x,y,30,30,null);
        for(int k=0;k<4;k++)box(x+36,y+4+k*6,54+(i*17+k*21)%30,3,0x8d5237);
    }
    save("codex/floating");
    begin(32,32);
    for(int y=2;y<30;y++){
        int r=(int)(Math.sin(Math.PI*(y-2)/28)*y*.36);
        box(16-r,y,2*r+1,1,gold);
        if(r>1)box(18-r,y,r*2-3,1,0xffffee);
    }
    save("ritual/response");
    begin(32,32);box(4,2,24,28,0x28151a);box(5,3,22,25,0x843928);box(8,4,18,22,0x492025);
    box(6,28,20,1,0xe9ca91);box(20,26,3,5,red);
    for(int y:new int[]{3,24})for(int x:new int[]{5,23})box(x,y,4,3,gold);
    g.translate(9,7);glyph(1,gold);save("item/grimorio");
    begin(32,32);line(0x23151c,5,4,28,23,9);line(0x99542e,3,4,28,23,9);line(gold,1,4,27,22,9);
    line(0x4b1d1b,7,19,13,25,7);line(gold,5,19,13,25,7);line(0xffecba,6,23,9,27,5);
    line(red,4,26,6,29,2);line(dark,2,17,11,21,15);save("item/cinzel");
    begin(512,512);
    ring(222,dark,8);ring(222,red,4);ring(215,gold,2);
    for(int i=0;i<4;i++){diamond(256,17,10,gold);box(253,14,6,6,red);g.rotate(Math.PI/2,256,256);}
    save("ritual/rim");
    begin(512,512);for(int r:new int[]{155,109}){ring(r,dark,7);ring(r,red,4);ring(r-4,gold,1);}save("ritual/bond");
    begin(512,512);
    for(int i=0;i<8;i++){diamond(256,101,10,dark);diamond(256,101,7,gold);box(254,99,4,4,white);g.rotate(Math.PI/4,256,256);}
    save("ritual/nodes");
    begin(512,512);
    for(int i=0;i<4;i++){line(red,4,256,102,256,185);line(gold,2,256,148,256,185);g.rotate(Math.PI/2,256,256);}
    save("ritual/flow");
    begin(512,512);
    for(int i=0;i<9;i++){
        line(i%2==0?gold:red,3,256,250,250,245,249,238,256,232,254,239,259,245,256,250);
        g.rotate(Math.PI*2/9,256,256);
    }
    box(252,252,8,8,white);save("ritual/crest");
    begin(512,512);
    for(String id:new String[]{"rim","red_circle_outer_runes","bond","red_circle_inner_runes","red_circle_core","nodes","flow","crest","circle_mask"})
        g.drawImage(ImageIO.read(new File(dir+"ritual/"+id+".png")),0,0,null);
    for(int i=0;i<6;i++){
        double a=i*Math.PI/3;
        g.drawImage(ImageIO.read(new File(dir+"codex/l"+i+".png")),(int)(246+Math.sin(a)*95),(int)(246-Math.cos(a)*95),20,20,null);
    }
    ImageIO.write(im,"png",new File("previews/Travessia.png"));
 }
}