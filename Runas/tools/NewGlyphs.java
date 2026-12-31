import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Clean 128x128 ink redraw of the 12 approved new glyphs. Shapes stay the same. */
class NewGlyphs {
    static final Path DIR=Path.of("src/main/resources/assets/nymora_runas/textures/codex/ink");
    static final int INK=0x40261c,STROKE=7;
    static BufferedImage img;
    static Graphics2D g;

    static void begin(){
        img=new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();
        g.setColor(new Color(INK));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setStroke(new BasicStroke(STROKE,BasicStroke.CAP_BUTT,BasicStroke.JOIN_BEVEL));
    }
    static void save(String name)throws Exception{
        g.dispose();
        ImageIO.write(img,"png",DIR.resolve(name+".png").toFile());
    }
    static void line(int... p){
        var path=new Path2D.Float();
        path.moveTo(p[0],p[1]);
        for(int i=2;i<p.length;i+=2)path.lineTo(p[i],p[i+1]);
        g.draw(path);
        cap(p[0],p[1]);
        cap(p[p.length-2],p[p.length-1]);
    }
    static void cap(int x,int y){
        int h=STROKE/2;
        g.fillPolygon(new int[]{x-h,x+h,x+h,x-h},new int[]{y-h+2,y-h,y+h-2,y+h},4);
    }
    static void dot(int x,int y,int r){
        g.fillOval(x-r,y-r,2*r,2*r);
    }
    static void ring(int x,int y,int r){
        g.setStroke(new BasicStroke(4));
        g.drawOval(x-r,y-r,2*r,2*r);
        g.setStroke(new BasicStroke(STROKE,BasicStroke.CAP_BUTT,BasicStroke.JOIN_BEVEL));
    }

    static void f(){
        line(40,54,88,54);
        dot(40,54,6);dot(88,54,6);
        line(64,54,64,80);
    }
    static void glyphG(){
        line(48,38,80,38);
        line(48,38,48,70);
        line(80,38,80,70);
        line(48,70,36,84);
        line(80,70,92,84);
        g.fillRect(84,20,8,8);
    }
    static void j(){
        line(76,16,76,40);
        line(90,16,90,50);
        line(64,40,76,40);
        line(64,40,64,68);
        line(64,50,90,50);
        line(46,68,78,68);
        line(64,68,64,86);
        dot(64,96,6);
    }
    static void k(){
        line(44,16,44,112);
        line(84,16,84,112);
        line(44,40,84,80);
    }
    static void l(){
        line(46,40,46,86);
        line(46,86,70,86);
        line(70,78,78,86);
        line(70,86,98,110);
    }
    static void p(){
        line(38,26,90,26);
        line(38,26,64,50);
        line(90,26,64,50);
        line(64,50,64,76);
    }
    static void q(){
        line(80,26,38,70,80,70,80,26);
        line(80,70,98,88);
        dot(102,96,6);
    }
    static void t(){
        line(64,42,64,114);
        line(40,54,88,54);
        line(46,70,82,70);
        dot(48,88,5);dot(80,88,5);
    }
    static void w(){
        line(38,22,92,22);
        line(46,22,46,78);
        line(64,22,64,60);
        line(82,22,82,46);
    }
    static void x(){
        line(40,20,88,20);
        line(40,74,88,74);
        line(46,20,82,74);
        line(82,20,46,74);
        line(32,47,44,47);
        line(84,47,96,47);
    }
    static void y(){
        line(40,26,40,44,46,54,56,62);
        line(52,26,52,42,58,52,62,58);
        line(76,26,76,42,70,52,66,58);
        line(88,26,88,44,82,54,72,62);
        line(50,62,78,62);
        line(64,62,64,86);
        dot(64,96,6);
    }
    static void z(){
        line(40,24,40,38,48,50,58,58,64,60);
        line(88,24,88,38,80,50,70,58,64,60);
        line(64,60,64,70);
        line(40,106,40,92,48,80,58,72,64,70);
        line(88,106,88,92,80,80,70,72,64,70);
    }

    public static void main(String[] args)throws Exception{
        Files.createDirectories(DIR);
        begin();f();save("letter_f");
        begin();glyphG();save("letter_g");
        begin();j();save("letter_j");
        begin();k();save("letter_k");
        begin();l();save("letter_l");
        begin();p();save("letter_p");
        begin();q();save("letter_q");
        begin();t();save("letter_t");
        begin();w();save("letter_w");
        begin();x();save("letter_x");
        begin();y();save("letter_y");
        begin();z();save("letter_z");
        System.out.println("wrote 12 clean glyphs");
    }
}
