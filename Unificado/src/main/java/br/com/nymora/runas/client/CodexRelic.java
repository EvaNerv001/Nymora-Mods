package br.com.nymora.runas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Rotatable essence crystal drawn inside the Grimório. */
final class CodexRelic {
    private static final float[] LIGHT=norm(-0.35f,0.72f,0.58f);
    private final List<int[]> hits=new ArrayList<>();
    private float yaw=28,pitch=18,zoom=1;
    private boolean drag;
    private double lastX,lastY;

    void beginFrame(){hits.clear();}
    boolean dragging(){return drag;}
    void release(){drag=false;}
    void cancel(){drag=false;}

    boolean hover(int x,int y){
        for(int[] hit:hits)if(inside(hit,x,y))return true;
        return false;
    }
    boolean press(int x,int y){
        if(!hover(x,y))return false;
        drag=true;lastX=x;lastY=y;return true;
    }
    boolean drag(int x,int y){
        if(!drag)return false;
        yaw+=(float)((x-lastX)*0.85);
        pitch=Math.clamp(pitch+(float)((y-lastY)*0.7),-68f,68f);
        lastX=x;lastY=y;return true;
    }
    boolean zoom(double dy){
        zoom=Math.clamp(zoom+(float)dy*0.08f,0.72f,1.42f);
        return true;
    }

    void draw(GuiGraphics g,int cx,int cy,int radius,float phase){
        hits.add(new int[]{cx,cy,radius});
        float idle=drag?0:phase*16f;
        float size=radius*0.78f*zoom;
        g.flush();
        PoseStack pose=g.pose();
        pose.pushPose();
        pose.translate(cx,cy,90);
        pose.scale(size,-size,size);
        pose.mulPose(Axis.YP.rotationDegrees(yaw+idle));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        Matrix4f matrix=pose.last().pose();
        List<Face> faces=new ArrayList<>();
        crystal(faces,1f,false);
        crystal(faces,0.46f,true);
        ring(faces,1.18f,0.07f);
        faces.sort(Comparator.comparingDouble(face->depth(matrix,face)));
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1,1,1,1);
        BufferBuilder buffer=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        for(Face face:faces)emit(buffer,matrix,face);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        pose.popPose();
        RenderSystem.enableDepthTest();
    }

    private static void crystal(List<Face> faces,float scale,boolean core){
        int sides=6;
        float[][] top=new float[sides][],bot=new float[sides][];
        float peak=1.22f*scale,waist=0.78f*scale,mid=0.18f*scale;
        for(int i=0;i<sides;i++){
            double a=i*Math.PI*2/sides+Math.PI/6;
            float x=(float)Math.cos(a)*waist,z=(float)Math.sin(a)*waist;
            top[i]=new float[]{x,mid,z};
            bot[i]=new float[]{x,-mid,z};
        }
        float[] apex={0,peak,0},nadir={0,-peak,0};
        for(int i=0;i<sides;i++){
            int n=(i+1)%sides;
            faces.add(face(core,apex,top[n],top[i],top[i]));
            faces.add(face(core,nadir,bot[i],bot[n],bot[n]));
            faces.add(face(core,top[i],top[n],bot[n],bot[i]));
        }
    }
    private static void ring(List<Face> faces,float radius,float thick){
        int sides=18;
        for(int i=0;i<sides;i++){
            double a=i*Math.PI*2/sides,b=(i+1)*Math.PI*2/sides;
            float[] p0=pt(a,radius-thick,thick),p1=pt(b,radius-thick,thick);
            float[] p2=pt(b,radius+thick,thick),p3=pt(a,radius+thick,thick);
            float[] q0=pt(a,radius-thick,-thick),q1=pt(b,radius-thick,-thick);
            float[] q2=pt(b,radius+thick,-thick),q3=pt(a,radius+thick,-thick);
            faces.add(shade(p0,p1,p2,p3,0xc4a15a,210));
            faces.add(shade(q3,q2,q1,q0,0x8d6a38,200));
            faces.add(shade(p3,p2,q2,q3,0xe4c27a,220));
            faces.add(shade(q0,q1,p1,p0,0x6a4a28,190));
        }
    }
    private static float[] pt(double a,float r,float y){
        return new float[]{(float)Math.cos(a)*r,y,(float)Math.sin(a)*r};
    }
    private static Face face(boolean core,float[] a,float[] b,float[] c,float[] d){
        float[] n=normal(a,b,c);
        float lit=Math.clamp(n[0]*LIGHT[0]+n[1]*LIGHT[1]+n[2]*LIGHT[2],0,1);
        int rgb=core?mix(0xffe7a0,0xffcf68,lit):mix(0x5a2a1c,0xe0b15a,lit);
        if(!core&&lit>0.82f)rgb=mix(rgb,0xfff1c2,0.45f);
        return shade(a,b,c,d,rgb,core?255:236);
    }
    private static Face shade(float[] a,float[] b,float[] c,float[] d,int rgb,int alpha){
        float depth=(a[2]+b[2]+c[2]+d[2])*0.25f;
        return new Face(new float[][]{a,b,c,d},(alpha<<24)|(rgb&0xffffff),depth);
    }
    private static void emit(BufferBuilder buffer,Matrix4f matrix,Face face){
        for(float[] p:face.pts){
            Vector3f v=matrix.transformPosition(p[0],p[1],p[2],new Vector3f());
            buffer.addVertex(v.x,v.y,v.z).setColor(face.color);
        }
    }
    private static float depth(Matrix4f matrix,Face face){
        float z=0;
        for(float[] p:face.pts)z+=matrix.transformPosition(p[0],p[1],p[2],new Vector3f()).z;
        return z/face.pts.length;
    }
    private static float[] normal(float[] a,float[] b,float[] c){
        float ux=b[0]-a[0],uy=b[1]-a[1],uz=b[2]-a[2];
        float vx=c[0]-a[0],vy=c[1]-a[1],vz=c[2]-a[2];
        return norm(uy*vz-uz*vy,uz*vx-ux*vz,ux*vy-uy*vx);
    }
    private static float[] norm(float x,float y,float z){
        float l=(float)Math.sqrt(x*x+y*y+z*z);
        return l<1e-5f?new float[]{0,1,0}:new float[]{x/l,y/l,z/l};
    }
    private static int mix(int a,int b,float t){
        t=Math.clamp(t,0,1);
        int ar=(a>>16)&255,ag=(a>>8)&255,ab=a&255;
        int br=(b>>16)&255,bg=(b>>8)&255,bb=b&255;
        return (Math.round(ar+(br-ar)*t)<<16)|(Math.round(ag+(bg-ag)*t)<<8)|Math.round(ab+(bb-ab)*t);
    }
    private static boolean inside(int[] hit,int x,int y){
        int dx=x-hit[0],dy=y-hit[1];
        return dx*dx+dy*dy<=hit[2]*hit[2];
    }
    private record Face(float[][] pts,int color,float depth){}
}
