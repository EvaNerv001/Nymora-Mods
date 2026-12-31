import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
class Gui {
 static BufferedImage canvas;
 static Graphics2D g;
 static String dir="src/main/resources/assets/nymora_runas/textures/gui/";
 static void begin(int w,int h){canvas=new BufferedImage(w,h,2);g=canvas.createGraphics();}
 static void rect(int x,int y,int w,int h,int c){g.setColor(new Color(c));g.fillRect(x,y,w,h);}
 static void frame(int x,int y,int w,int h,int c){g.setColor(new Color(c));g.drawRect(x,y,w-1,h-1);}
 static void save(String id)throws Exception{ImageIO.write(canvas,"png",new File(dir+id+".png"));}
 static void wood(int w,int h,int c){
    rect(0,0,w,h,c);
    for(int y=2;y<h-1;y+=3)for(int x=y%5;x<w-6;x+=19){
        rect(x,y,4+(y+x)%8,1,c+0x050302);
        if((x+y)%3==0)rect(x+3,y+1,4,1,c-0x040202);
    }
    frame(0,0,w,h,0x180f16);frame(1,1,w-2,h-2,0x875736);
    rect(2,2,w-4,1,0x623c2b);rect(2,h-3,w-4,1,0x26171a);
 }
 static void panel()throws Exception{
    begin(320,190);wood(320,190,0x3a2520);
    rect(2,2,316,186,0x20191b);
    rect(3,3,314,22,0x302122);rect(9,25,302,1,0x75482d);
    for(int i=0;i<4;i++){
      int x=i%2==0?1:318,y=i<2?1:188,u=i%2==0?1:-1,v=i<2?1:-1;
      for(int a=0;a<13;a++)for(int b=0;b<13;b++){
        if(a+b>12||a>=5&&b>=5)continue;
        rect(x+u*a,y+v*b,1,1,a+b==12?0x503225:a==0||b==0?0xd29954:0x92603a);
      }
      rect(x+u*3,y+v*3,2,2,0x40211d);rect(x+u*3,y+v*3,1,1,0xffda85);
    }
    for(int i:new int[]{81,239}){
        rect(i-22,15,45,1,0x895331);rect(i-3,13,7,5,0x302122);
        rect(i-1,13,3,5,0xd29246);rect(i-2,14,5,3,0xd29246);rect(i-1,14,3,3,0x992f25);
    }
    rect(163,30,148,124,0xcba979);rect(164,31,146,122,0xead2a0);
    for(int i:new int[]{164,309})for(int y:new int[]{31,151})rect(i,y,1,2,0xcba979);
    rect(188,85,98,1,0xc6985e);
    rect(11,157,298,1,0x65432c);
    save("panel");
 }
 static void icon(int i,String... rows)throws Exception{
    begin(16,16);int y=(16-rows.length)/2;
    int[] colors={0x19151b,0x67332c,0xad4631,0xf09240,0xf6cf78,0x725040,0xd19a60,0xfbe4ae,0x365049,0x64945b,0xadbe64,0x536072,0x94a8ac,0xd3dfd7};
    for(String s:rows){
     for(int x=0;x<s.length();x++){
        int n=Character.digit(s.charAt(x),16);
        if(n>=0)rect(x+(16-s.length())/2,y,1,1,colors[n]);
     }y++;
    }
    save("icon"+i);
 }
 static void at(String name,int x,int y)throws Exception{g.drawImage(ImageIO.read(new File(dir+name+".png")),x,y,null);}
 static void label(String text,int x,int y,int color){g.setColor(new Color(color));g.drawString(text,x,y);}
 public static void main(String[] args)throws Exception{
    panel();
    for(int i=0;i<3;i++){
      begin(145,23);
      if(i==1){
        rect(0,0,145,23,0x523224);rect(0,2,1,19,0xe1a953);
        rect(3,9,1,5,0xc74b2b);
      }else rect(5,22,135,1,0x49332a);
      save("row"+i);
    }
    begin(102,21);rect(1,1,100,19,0x783023);
    frame(1,1,100,19,0xca9653);
    for(int x:new int[]{7,94}){rect(x,9,1,3,0xd7994a);rect(x-1,10,3,1,0xd7994a);}
    save("button");
    begin(14,14);
    for(int i=3;i<=10;i++){rect(i,i,1,1,0xffdd99);rect(13-i,i,1,1,0xffdd99);}save("close");
    begin(32,32);
    for(int i=0;i<4;i++){
      g.setColor(new Color(0x8b3f27));g.drawOval(3,3,25,25);g.drawRect(10,10,11,11);
      g.drawLine(6,6,10,10);g.drawLine(15,3,15,10);
      rect(14,1,4,4,0x9b4c26);rect(15,2,2,2,0xffd57b);rect(9,9,3,3,0x6a3022);
      g.rotate(Math.PI/2,16,16);
    }
    rect(13,13,6,6,0x8a3821);rect(14,14,4,4,0xef9437);save("spirit");
    icon(0,"......0......",".....020..00.","....02320.10.","...023332010.","..0222222210.",".021777771220","0006444446000","..067111760..","..067101760..","..065101560..","..011111110..");
    icon(1,".....0.....","....0A0....","...0A990...","..0A99980..","...08990...","..0A99980..",".0A9998880.","..0088800..",".099999880.","09999888880","00000800000","....0560...","....0550...");
    icon(2,"00..00..00","0D00DC00C0","0DCCCCCCB0","0BBBBBBBB0",".0DCCCCB0.",".0CC00CB0.",".0BC00CB0.",".0CCCCCB0.",".0CCBBBC0.",".0CB00BB0.","0DCB00BBB0","0000000000");
    icon(3,".....4.....","....474....","...47734...","..4773324..",".473332224.","..4322224..","...42214...","....414....",".....4.....");
    icon(4,"...4444...","..46......",".46.......","46.....4..","46....474.","46.....4..","46........",".46......4","..4666644.","...4444...");
    begin(320,190);at("panel",0,0);at("close",296,9);g.drawImage(ImageIO.read(new File(dir+"spirit.png")),225,40,24,24,null);at("button",186,161);
    g.setFont(new Font("Dialog",Font.PLAIN,9));label("TRAVESSIA RÚNICA",108,20,0xffda8e);
    String[] names={"Santuário","Bosque de cedros","Fortaleza","Vínculo vazio","Vínculo vazio"};
    for(int i=0;i<5;i++){int y=31+i*25;at("row"+(i==0?1:i>2?2:0),11,y);if(i<3)at("icon"+i,17,y+4);label(names[i],41,y+15,i>2?0x837673:0xffe3b3);}
    label("Santuário",210,82,0x4a281d);label("Mundo Superior",202,100,0x4a281d);
    label("X 128   Y 68   Z -412",185,116,0x4a281d);label("432 blocos",209,136,0x4a281d);
    label("3/5 vínculos",55,175,0xddb984);label("ATRAVESSAR",206,175,0xffdd99);
    var out=new BufferedImage(960,570,2);out.createGraphics().drawImage(canvas,0,0,960,570,null);
    ImageIO.write(out,"png",new File("previews/Interface.png"));
 }
}