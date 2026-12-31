import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
class Assets {
 static String root="src/main/resources/assets/nymora_runas/textures/";
 static BufferedImage img(int w,int h){return new BufferedImage(w,h,2);}
 static void save(BufferedImage im,String f)throws Exception{ImageIO.write(im,"png",new File(root+f+".png"));}
 static void preview(BufferedImage im,String f,int n)throws Exception{
  var out=img(im.getWidth()*n,im.getHeight()*n);
  var g=out.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  g.drawImage(im,0,0,out.getWidth(),out.getHeight(),null);g.dispose();
  ImageIO.write(out,"png",new File("previews/"+f+".png"));
 }
 static int[] pal={0x241720,0x42242a,0x66382b,0x965732,0xc48a48,0xebbb69,0xffdf91,0x283035,0x414246,0x631e2b,0xb52f33,0xf05638,0xaf451c,0xea791e,0xffba32,0xfff4b0,0xffebc9};
 static void stamp(BufferedImage im,int x,int y,int step,String... rows){
   var g=im.createGraphics();
   for(String row:rows){
    for(int i=0;i<row.length();i++){
     int k="0123456789ABCDEFG".indexOf(row.charAt(i));
     if(k<0)continue;
     g.setColor(new Color(pal[k]));g.fillRect(x+i*step,y,step,step);
    }
    y+=step;
   }g.dispose();
 }
 static void compass()throws Exception{
   var im=img(32,32);
   stamp(im,11,2,1,"..000000",".06555430","0640..030","050...030","043000030",".0224420");
   stamp(im,17,4,1,".09990","09BAA9000","09AA9BAA90",".099099A900",".......9A90","........990");
   // Paired rows of the bezel, with an inset enamel dial.
   int[] widths={4,6,8,9,10,10,11,11,12,12,12,12,12,12,11,11,10,10,9,8,6,4};
   for(int y=0;y<22;y++)for(int x=16-widths[y];x<16+widths[y];x++){
     double d=Math.hypot(x-15.5,(y-10.5)*1.08);
     int tone=x+y<23?1:0;
     int c=x==16-widths[y]||x==15+widths[y]||y==0||y==21?0:
       d>10?3+tone:d>9?5+tone:d>8?2+tone:d>7?0:d>6?8:7;
     im.setRGB(x,y+8,0xff000000|pal[c]);
   }
   stamp(im,13,8,1,"000000","455543","022220","..65","..43");
   stamp(im,5,17,1,".0..................0","46543............34543","34221............12232");
   stamp(im,14,24,1,".45.",".32.","0550","0330");
   stamp(im,10,12,1,".........90","........9B0","....0009BA0","..00EEBAA0",".0EFFEBB90","0DFEEBA9DC0","0DEAB60DDC0","0EA922EEC0",".0C22EEC0","..02DD00","..1000",".010");
   save(im,"item/vinculo");preview(im,"Bussola",14);
 }
 static void ring(Graphics2D g,int r,int c,int w){
   g.setStroke(new BasicStroke(w));g.setColor(new Color(c));g.drawOval(256-r,256-r,r*2,r*2);
 }
 // Rasterize pigment once. Neighbours determine edge wear, never render time.
 static BufferedImage chalk(BufferedImage source,boolean red){
    var dst=img(512,512);
    int[] palette=red?new int[]{0x9d3132,0xc94236,0xe05341,0xf47150}:
        new int[]{0xb8ad96,0xd9ceb6,0xeee5ce,0xf4ecd9};
    for(int y=2;y<510;y++)for(int x=2;x<510;x++){
        int count=0;
        for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++)if(source.getRGB(x+i,y+j)!=0)count++;
        int n=(x/2*73856093)^(y/2*19349663);n^=n>>>13;
        if(count<4||count<5&&(n&7)==0)continue;
        int tone=count<5?0:count<8?1:((n&15)==1?1:2+(n&1));
        dst.setRGB(x,y,((count<5?168:244)<<24)|palette[tone]);
    }
    return dst;
 }
 public static void main(String[] args)throws Exception{
   new File("previews").mkdirs();
   compass();
   String[] layers={"base","outer_runes","inner_runes","core","mask","glow"};
   BufferedImage[] a=new BufferedImage[6];
   for(int i=0;i<6;i++)a[i]=img(512,512);
   var g=a[0].createGraphics();
   for(int r:new int[]{221,155,108}){
     ring(g,r,0x491e20,8);ring(g,r,0xa4462b,5);ring(g,r-1,0xda8645,1);
   }
   for(int i=0;i<4;i++){
     g.setColor(new Color(0x451924));g.fillPolygon(new int[]{256,268,256,244},new int[]{4,16,28,16},4);
     g.setColor(new Color(0xbd562d));g.fillPolygon(new int[]{256,265,256,247},new int[]{7,16,25,16},4);
     g.setColor(new Color(0xffcb64));g.fillRect(253,13,6,6);g.rotate(Math.PI/2,256,256);
   }g.dispose();
   g=a[3].createGraphics();
   for(int w:new int[]{5,3}){
    int c=w==5?0x501d20:0xb45a33;
    ring(g,84,c,w);ring(g,18,c,w);
    g.drawRect(220,220,72,72);
    for(int i=0;i<4;i++){
     g.drawLine(256,148,256,220);g.drawLine(197,197,220,220);
     g.drawLine(220,220,244,244);g.rotate(Math.PI/2,256,256);
    }
   }
   for(int i=0;i<4;i++){
    g.setColor(new Color(0x512121));g.setComposite(AlphaComposite.Clear);g.fillRect(209,209,22,22);g.setComposite(AlphaComposite.SrcOver);g.fillRect(249,165,14,14);
    g.setColor(new Color(0xd28044));g.setStroke(new BasicStroke(3));g.drawRect(212,212,16,16);g.fillRect(253,169,6,6);
    g.rotate(Math.PI/2,256,256);
   }g.dispose();
   stamp(a[4],232,459,3,"0..............0","0G0..........0G0","0GA00......00AG0","0GAA0GGGGGG0AAG0","0GGGG66AA66GGGG0","0GGAGGG66GGGAGG0","0GGAAGGGGGGAAGG0",".0GGGGGGGGGGGG0.",".0A000GGGG000A0.",".0GA900GG009AG0.",".0GGGAGGGGAGGG0.","..0GGAG00GAGG0..","...0GGG99GGG0...","....0GGAAGG0....",".....00GG00.....",".......00.......");
   var paths=java.nio.file.Files.readAllLines(java.nio.file.Path.of("build/runes.txt"));
   for(int ring=0;ring<2;ring++){
     String[] words=paths.get(ring).split(" ");
     double unit=2*Math.PI/(String.join("",words).length()+1.1*words.length),offset=0;
     for(int i=0;i<words.length;i++){
       var word=img(512,512);
       for(char ch:words[i].toCharArray()){
         g=word.createGraphics();
         g.translate(256,256);g.rotate((offset+.55)*unit);g.translate(0,ring==0?-192:-131);
         double scale=ring==0?1.01:.69;
         g.scale(scale,scale);g.translate(-12,-16);
         for(int pass=1;pass<2;pass++){
           g.setColor(new java.awt.Color(pass==0?0x501f21:0xc6693c));
           g.setStroke(new java.awt.BasicStroke((ring==0?4.1f:4.5f)+(pass==0?2.4f:0),1,1));
           for(String line:paths.subList(2,paths.size())){
             if(line.charAt(0)!=ch)continue;
             String[] v=line.split(" ");
             double x=Double.parseDouble(v[2]),y=Double.parseDouble(v[3]);
             if(v[1].equals("line")){
               var path=new java.awt.geom.Path2D.Double();path.moveTo(x,y);
               for(int n=4;n<v.length;n+=2)path.lineTo(Double.parseDouble(v[n]),Double.parseDouble(v[n+1]));
               g.draw(path);
             }else{
               double r=Double.parseDouble(v[4]);
               var dot=new java.awt.geom.Ellipse2D.Double(x-r,y-r,2*r,2*r);
               if(v[1].equals("dot"))g.fill(dot);else g.draw(dot);
             }
           }
         }
         g.dispose();offset++;
       }
       offset+=1.1;
       a[ring+1].createGraphics().drawImage(word,0,0,null);
       if(ring==0){
          save(chalk(word,false),"ritual/arc_"+i);
          save(chalk(word,true),"ritual/red_arc_"+i);
       }
     }
   }

   for(int i=1;i<=3;i++){
    var lit=img(512,512);
    for(int y=0;y<512;y++)for(int x=0;x<512;x++){
      int pixel=a[i].getRGB(x,y);
      if((pixel>>>24)>0){
        boolean edge=(pixel>>16&255)<135;
        lit.setRGB(x,y,edge?0xffaa2923:i==3?0xffff8838:0xffed4430);
      }
    }
    save(lit,"ritual/lit_"+layers[i]);
   }
   var heart=img(512,512);
   for(int y=220;y<292;y++)for(int x=220;x<292;x++){
    double d=Math.hypot(x-256,y-256);
    int alpha=(int)(220*Math.exp(-d*d/220));
    heart.setRGB(x,y,alpha<<24|0xffedaa);
   }
   save(heart,"ritual/heart");
   var crimson=img(512,512);
   for(int i=0;i<4;i++){
      var red=chalk(a[i],true);
      save(red,"ritual/red_circle_"+layers[i]);
      crimson.createGraphics().drawImage(red,0,0,null);
      a[i]=chalk(a[i],false);
   }
   crimson.createGraphics().drawImage(a[4],0,0,null);
   preview(crimson,"Crimson",1);
   var all=img(512,512);
   for(int i=0;i<5;i++)all.createGraphics().drawImage(a[i],0,0,null);
   for(int y=0;y<512;y++)for(int x=0;x<512;x++){
    double r=Math.hypot(x-256,y-256);
    double d=Math.min(Math.abs(r-221),Math.min(Math.abs(r-155),Math.abs(r-108)));
    int alpha=(int)(102*Math.exp(-d*d/160)+140*Math.exp(-r*r/3000));
    a[5].setRGB(x,y,(alpha<<24)|0xffcc76);
   }
   for(int i=0;i<6;i++)save(a[i],"ritual/circle_"+layers[i]);
   var proof=img(1024,512);
   g=proof.createGraphics();
   for(int i=0;i<2;i++){
    g.setColor(new Color(i==0?0x24252b:0xc1b69d));g.fillRect(i*512,0,512,512);
    g.drawImage(all,i*512,0,null);
   }
   g.drawImage(a[5],512,0,null);
   for(String id:new String[]{"lit_outer_runes","lit_inner_runes","lit_core","heart"})
      g.drawImage(ImageIO.read(new File(root+"ritual/"+id+".png")),512,0,null);
   g.dispose();preview(proof,"Camadas",1);
   preview(all,"Giz",1);
   var material=img(16,16);
   g=material.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,16,16);g.dispose();
   save(material,"ritual/veil");
   var aura=img(128,128);
   for(int y=0;y<128;y++)for(int x=0;x<128;x++){
     double f=Math.max(0,1-Math.hypot(x-63.5,y-63.5)/63);
     aura.setRGB(x,y,((int)(255*f*f)<<24)|0xffe7a0);
   }
   save(aura,"ritual/aura");
   preview(all,"Circulo",1);ImageIO.write(all,"png",new File("preview_circulo.png"));
   var wave=img(512,512);ring(wave.createGraphics(),232,0xffcd75,4);ring(wave.createGraphics(),224,0xc6622b,2);save(wave,"ritual/wave");
 }
}