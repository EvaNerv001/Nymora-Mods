package br.com.nymora.runas;
import java.io.*;

import javax.imageio.ImageIO;
import static br.com.nymora.runas.ScribeMotion.*;

final class ScribeTest {

    private static void require(boolean valid,String what){
        if(!valid)throw new AssertionError(what);
    }
    static void check(){
        for(int fps:new int[]{60,90,144})for(int duration:new int[]{100,140,360}){
            int frames=fps*duration/20;
            for(int i=0;i<=frames;i++){
                float t=(float)i/frames,k=kneel(t);
                double bottom=hip(k)+6*Math.cos(thigh(k))+6*Math.cos(shin(k))+2.19*Math.sin(shin(k));
                double foot=hip(k)+6*Math.cos(support(k))+6;
                require(Math.abs(bottom-24)<.001&&foot<24.001,"leg clearance");
                require(Float.isFinite(sweep(t)+flick(t)),"hand");
                require(ScribeShot.distance(t,4)>2&&ScribeShot.pitch(t)<61,"framing");
                if(i==0||i==frames)require(weight(t)==0&&ScribeShot.envelope(t)==0,"restore");
            }
        }
        String[] names={"rim","bond","red_circle_core","flow","crest","nodes","red_circle_outer_runes",
            "red_circle_inner_runes","l0","l1","l2","l3","l4","l5"};
        String base="/assets/nymora_runas/";
        try(var data=new DataInputStream(ScribeTest.class.getResourceAsStream(base+"scribe.bin"))){
            for(int i=0;i<names.length;i++){
                int width=data.readUnsignedShort(),count=data.readUnsignedShort();
                boolean[] points=new boolean[width*width];
                for(int j=0;j<count;j++){
                    int x=data.readUnsignedShort(),y=data.readUnsignedShort();
                    require(!points[y*width+x],"duplicate");points[y*width+x]=true;
                }
                try(var stream=ScribeTest.class.getResourceAsStream(base+"textures/"+(i<8?"ritual/":"codex/")+names[i]+".png")){
                    var img=ImageIO.read(stream);
                    for(int j=0;j<points.length;j++)require(points[j]==((img.getRGB(j%width,j/width)>>>24)!=0),names[i]);
                }
            }
            require(data.read()==-1,"extra paths");
        }catch(IOException ex){throw new AssertionError(ex);}
        System.out.println("Scribe: pose, camera, and V5 masks OK");
    }
}
