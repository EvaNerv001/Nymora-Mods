import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.lang.Math.*;

/** Development only. Store positions, never decoded or recoloured copies of the artwork. */
public class ScribePaths {
    static final Path ROOT=Path.of("src/main/resources/assets/nymora_runas");
    static final String[] LAYERS={"rim","bond","red_circle_core","flow","crest","nodes",
        "red_circle_outer_runes","red_circle_inner_runes","l0","l1","l2","l3","l4","l5"};
    static final double[][] ANGLES={{12,25.5,39,53,78,90,103,116,128,142.5,167,180,193.5,206,218.5,243.5,270,283,295.5,308,320.5,334,347},
        {19,57,76,96,115,134,151,171,189,225,246,264.5,303,322,341}};
    static double angle(double x,double y){return (atan2(x,-y)/(PI*2)+1)%1;}
    record Dot(int x,int y,double order,double top){
        double distance(Dot p){return (x-p.x)*(x-p.x)+(y-p.y)*(y-p.y);}
    }
    static Dot key(int layer,int x,int y,int w){
        double a=x+.5-w*.5,b=y+.5-w*.5,r=hypot(a,b),f=angle(a,b);
        double key=f,top=b;
        switch(layer){
            case 1 -> key=r>64?f:2-f;
            case 2 -> {
                // Attribute crossings to the nearer of the upright and diagonal squares.
                boolean diamond=abs(abs(a)+abs(b)-38)<abs(max(abs(a),abs(b))-27)*sqrt(2);
                key=diamond?1+f:f;
            }
            case 3 -> key=floor(f*4+.5)%4+r/32;
            case 4 -> key=(r<10?1:0)+f;
            case 5 -> {
                int i=(int)round(f*6)%6;
                double theta=i*PI/3,dx=a-47*sin(theta),dy=b+47*cos(theta);
                key=i+angle(dx,dy);
            }
            case 6,7 -> {
                double min=999;
                double[] angles=ANGLES[layer-6];
                for(int i=0;i<angles.length;i++){
                    double d=abs(IEEEremainder(f*360-angles[i],360));
                    if(d<min){min=d; key=i;double theta=toRadians(angles[i]);
                        top=-a*sin(theta)+b*cos(theta)+.15*(a*cos(theta)+b*sin(theta));}
                }
            }
            default -> {if(layer>=8)key=0;}
        }
        return new Dot(x,y,key,top);
    }
    public static void main(String[] args)throws Exception{
        Path data=ROOT.resolve("scribe.bin");
        try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(data)))){
            for(int l=0;l<LAYERS.length;l++){
                var img=ImageIO.read(ROOT.resolve("textures/"+(l<8?"ritual/":"codex/")+LAYERS[l]+".png").toFile());
                int w=img.getWidth();List<Dot> pixels=new ArrayList<>();
                for(int y=0;y<w;y++)for(int x=0;x<w;x++)if((img.getRGB(x,y)>>>24)!=0)pixels.add(key(l,x,y,w));
                pixels.sort(Comparator.comparingDouble(Dot::order).thenComparingDouble(Dot::top));
                if(l>=6){
                    // Start each letter at its upper stroke and walk contiguous ink before lifting.
                    for(int i=1;i<pixels.size();i++){
                        Dot prev=pixels.get(i-1);
                        if(prev.order!=pixels.get(i).order)continue;
                        int best=i;
                        double dist=Double.MAX_VALUE;
                        for(int k=i;k<pixels.size()&&pixels.get(k).order==prev.order;k++){
                            double d=prev.distance(pixels.get(k));
                            if(d<dist){best=k;dist=d;if(d==1)break;}
                        }
                        Collections.swap(pixels,i,best);
                    }
                }
                out.writeShort(w);out.writeShort(pixels.size());
                for(Dot p:pixels){out.writeShort(p.x);out.writeShort(p.y);}
            }
        }
    }
}
