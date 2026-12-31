import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.*;
import br.com.nymora.runas.Penmanship;

class ManuscriptArt {
    static Path root=Path.of("src/main/resources/assets/nymora_runas/textures");
    static Path dir=root.resolve("codex/ink");
    static BufferedImage img;
    static Graphics2D g;
    static void init(int ink){
        img=new BufferedImage(128,128,2);g=img.createGraphics();
        g.setColor(new Color(ink));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
    }
    static void save(String name)throws Exception{
        g.dispose();ImageIO.write(img,"png",dir.resolve(name+".png").toFile());
    }
    static void line(int[] p,int w){
        g.setStroke(new BasicStroke(w,BasicStroke.CAP_BUTT,BasicStroke.JOIN_BEVEL));
        var path=new java.awt.geom.Path2D.Float();
        path.moveTo(p[0],p[1]);
        for(int i=2;i<p.length;i+=2)path.lineTo(p[i],p[i+1]);
        g.draw(path);
        for(int i=0;i<p.length;i+=p.length-2){
            int x=p[i],y=p[i+1],h=w/2;
            g.fillPolygon(new int[]{x-h,x+h,x+h,x-h},new int[]{y-h+2,y-h,y+h-2,y+h},4);
        }
    }
    public static void main(String[] args)throws Exception{
        Files.createDirectories(dir);
        for(int i=0;i<Penmanship.SIGNS.length;i++){
            var paths=Penmanship.SIGNS[i].paths();
            for(int variant=0;variant<3;variant++){
                init(variant==0?0x40261c:variant==1?0xe4a84d:0x885737);
                for(int[] points:paths)line(Arrays.stream(points).map(v->v*8).toArray(),variant==2?3:8);
                save((variant==0?"r":variant==1?"l":"guide")+i);
            }
        }
        var chars=new TreeMap<String,ArrayList<String>>();
        for(String s:Files.readAllLines(Path.of("build/runes.txt")).subList(2,Files.readAllLines(Path.of("build/runes.txt")).size()))
            chars.computeIfAbsent(s.substring(0,1),k->new ArrayList<>()).add(s);
        for(var entry:chars.entrySet()){
            init(0x40261c);
            for(String s:entry.getValue()){
                String[] fields=s.split(" ");
                int[] p=Arrays.stream(fields).skip(2).mapToInt(q->Math.round(Float.parseFloat(q)*3)).toArray();
                for(int i=0;i<(fields[1].equals("line")?p.length:2);i++)p[i]+=i%2==0?28:16;
                if(fields[1].equals("line"))line(p,7);
                else{
                    g.setStroke(new BasicStroke(4));
                    int r=p[2];
                    if(fields[1].equals("ring"))g.drawOval(p[0]-r,p[1]-r,2*r,2*r);
                    else g.fillOval(p[0]-r,p[1]-r,2*r,2*r);
                }
            }
            save("letter_"+entry.getKey().toLowerCase(Locale.ROOT));
        }
        var map=new BufferedImage(512,512,2);
        var pen=map.createGraphics();
        for(String layer:new String[]{"rim","red_circle_outer_runes","bond","red_circle_inner_runes","red_circle_core","nodes","flow","crest","circle_mask"}){
            var sheet=ImageIO.read(root.resolve("ritual/"+layer+".png").toFile());
            pen.drawImage(sheet,0,0,512,512,null);
        }
        for(int i=0;i<6;i++){
            double angle=i*Math.PI/3;
            int x=(int)Math.round(256+256*1.31/3.55*Math.sin(angle));
            int y=(int)Math.round(256-256*1.31/3.55*Math.cos(angle));
            pen.drawImage(ImageIO.read(root.resolve("codex/l"+i+".png").toFile()),x-9,y-9,19,19,null);
        }
        pen.dispose();
        for(int y=0;y<512;y++)for(int x=0;x<512;x++){
            int pixel=map.getRGB(x,y);
            if((pixel>>>24)>0)map.setRGB(x,y,(pixel&0xff000000)|0x492919);
        }
        ImageIO.write(map,"png",dir.resolve("v5.png").toFile());
        System.out.println(chars.keySet());
    }
}
