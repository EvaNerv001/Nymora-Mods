package br.com.nymora.runas.client;

import br.com.nymora.runas.Runas;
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
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * First-page manifestation: ancestral writing as living light.
 * Uses the approved letter textures only as alpha masks.
 */
final class CodexAura {
    private static final String LETTERS="ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final ResourceLocation[] GLYPHS=LETTERS.chars()
        .mapToObj(c->Runas.id("textures/codex/aura/letter_"+Character.toLowerCase((char)c)+".png"))
        .toArray(ResourceLocation[]::new);
    private static ShaderInstance glyphShader;

    private final List<int[]> hits=new ArrayList<>();
    private final List<Mark> marks=new ArrayList<>();
    private float yaw=18,pitch=12,zoom=1;
    private boolean drag;
    private double lastX,lastY;
    private long born=System.nanoTime();

    static void registerShader(RegisterShadersEvent event){
        try{
            event.registerShader(
                new ShaderInstance(event.getResourceProvider(),Runas.id("aura_glyph"),DefaultVertexFormat.POSITION_TEX_COLOR),
                shader->glyphShader=shader
            );
        }catch(IOException ex){
            throw new IllegalStateException("Shader da aura do Grimório não carregou.",ex);
        }
    }

    void awaken(){born=System.nanoTime();drag=false;}
    void beginFrame(){hits.clear();}
    boolean dragging(){return drag;}
    void release(){drag=false;}
    void cancel(){drag=false;}

    boolean hover(int x,int y){
        for(int[] hit:hits)if(inside(hit,x,y))return true;
        return false;
    }
    boolean press(int x,int y){return false;}
    boolean drag(int x,int y){return false;}
    boolean zoom(double dy){return false;}

    void draw(GuiGraphics g,int cx,int cy,int halfW,int halfH){
        hits.add(new int[]{cx-halfW,cy-halfH,cx+halfW,cy+halfH});
        float time=(System.nanoTime()-born)*1e-9f;
        float wake=smooth(time/1.05f);
        float rise=smooth((time-0.65f)/1.55f);
        float deepen=smooth((time-1.1f)/1.9f);
        float live=0.72f+0.28f*deepen;
        float span=Math.min(halfW/1.42f,halfH/1.48f);

        g.flush();
        Matrix4f gui=g.pose().last().pose();
        Vector3f clipA=gui.transformPosition(cx-halfW-2,cy-halfH-2,0,new Vector3f());
        Vector3f clipB=gui.transformPosition(cx+halfW+2,cy+halfH+4,0,new Vector3f());
        g.enableScissor(
            Math.round(Math.min(clipA.x,clipB.x)),Math.round(Math.min(clipA.y,clipB.y)),
            Math.round(Math.max(clipA.x,clipB.x)),Math.round(Math.max(clipA.y,clipB.y))
        );
        PoseStack pose=g.pose();
        pose.pushPose();
        pose.translate(cx,cy,80);
        pose.scale(span,-span,span);
        // Fixed page-space pedestal, independent of orbit rotation.
        marks.clear();
        seal(time,wake);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1,1,1,1);
        if(!marks.isEmpty()){
            BufferBuilder base=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(Mark mark:marks)emitColor(base,pose.last().pose(),mark);
            BufferUploader.drawWithShader(base.buildOrThrow());
        }
        pose.translate(0,0.15f,0);
        
        
        Matrix4f matrix=pose.last().pose();

        marks.clear();
        core(time,rise);
        orbits(time,rise);
        dust(time,rise,live);
        marks.sort(Comparator.comparingDouble(mark->depth(matrix,mark)));

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1,1,1,1);
        if(!marks.isEmpty()){
            BufferBuilder color=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(Mark mark:marks)emitColor(color,matrix,mark);
            BufferUploader.drawWithShader(color.buildOrThrow());
        }

        drawRunes(matrix,time,live);
        pose.popPose();
        g.disableScissor();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private static final float TAU=(float)(Math.PI*2);
    private static float[] orbit(int lane,float a,float radius){
        float turn=new float[]{-0.62f,0.62f,1.5707963f}[lane];
        float x=(float)Math.cos(a)*radius,y=(float)Math.sin(a)*radius*0.39f;
        return new float[]{x*(float)Math.cos(turn)-y*(float)Math.sin(turn),x*(float)Math.sin(turn)+y*(float)Math.cos(turn),(float)Math.sin(a)*radius*0.92f};
    }
    private void seal(float time,float wake){
        for(int ring=0;ring<2;ring++){
            float r=0.73f+ring*0.17f;
            for(int j=0;j<48;j++){
                float a=TAU*j/48,b=TAU*(j+1)/48;
                ribbonSegment(r*(float)Math.cos(a),-1.10f+r*0.15f*(float)Math.sin(a),0,r*(float)Math.cos(b),-1.10f+r*0.15f*(float)Math.sin(b),0,0.009f,0x997039,185);
            }
        }
        // Small fixed diamond, the same visual motif as the central crystal.
        float y=-1.10f;
        ribbonSegment(-0.13f,y,0,0,y+0.065f,0,0.012f,0x8d3025,210);
        ribbonSegment(0,y+0.065f,0,0.13f,y,0,0.012f,0x8d3025,210);
        ribbonSegment(0.13f,y,0,0,y-0.065f,0,0.012f,0x8d3025,210);
        ribbonSegment(0,y-0.065f,0,-0.13f,y,0,0.012f,0x8d3025,210);
    }
    private void core(float time,float rise){
        if(rise<0.01f)return;
        float r=0.15f*rise,h=0.28f*rise,cy=0.035f*(float)Math.sin(time*TAU/4);
        for(int i=0;i<6;i++){
            float a=TAU*i/6+time*TAU/8,b=TAU*(i+1)/6+time*TAU/8;
            float[] p={r*(float)Math.cos(a),cy,r*(float)Math.sin(a)},q={r*(float)Math.cos(b),cy,r*(float)Math.sin(b)};
            float[] top={0,cy+h,0},bottom={0,cy-h,0};
            quad(top,p,q,q,i%2==0?0xfff5ce:0xe3b65e,245);
            quad(bottom,q,p,p,i%2==0?0xd19a43:0xffe6a0,245);
        }
    }
    private void orbits(float time,float rise){
        if(rise<0.01f)return;
        for(int lane=0;lane<3;lane++){
            float r=0.91f*rise;
            for(int j=0;j<48;j++){
                float[] a=orbit(lane,TAU*j/48,r),b=orbit(lane,TAU*(j+1)/48,r);
                ribbonSegment(a[0],a[1],a[2],b[0],b[1],b[2],0.008f,0xa87832,Math.round(150*rise));
            }
        }
    }
    private void dust(float time,float rise,float live){
        for(int i=0;i<8;i++){
            float cycle=fract(time*0.18f+i*0.618f),a=i*2.399f+time*0.08f;
            float r=(0.24f+cycle*0.72f)*rise,x=r*(float)Math.cos(a),z=r*(float)Math.sin(a),y=-0.72f+cycle*1.55f;
            float s=0.008f+(i%3)*0.003f;
            quad(new float[]{x-s,y-s,z},new float[]{x+s,y-s,z},new float[]{x+s,y+s,z},new float[]{x-s,y+s,z},i%3==0?0xfff4d2:0xb88a42,Math.round(210*rise*(float)Math.sin(cycle*Math.PI)));
        }
    }
    private void drawRunes(Matrix4f matrix,float time,float live){
        List<RuneDraw> runes=new ArrayList<>(6);
        float rise=smooth((time-0.65f)/1.55f);
        for(int i=0;i<6;i++){
            int lane=i/2,slot=i%2;
            float period=new float[]{20,24,18}[lane];
            float a=TAU*slot/2+time*TAU/period*(lane==1?-1:1)+lane*1.25f;
            float[] p=orbit(lane,a,0.91f*rise);
            Vector3f center=matrix.transformPosition(p[0],p[1],p[2],new Vector3f());
            float phase=time+i*0.83f, cycle=phase%9;
            float fade=smooth(Math.min(cycle,9-cycle)/0.5f)*rise;
            int index=(i+(int)(phase/9)*5)%26;
            float half=matrix.transformDirection(0.095f+0.008f*(float)Math.sin(a),0,0,new Vector3f()).length();
            runes.add(new RuneDraw(index,center,half,fade,center.z));
        }
        runes.sort(Comparator.comparingDouble(rune->rune.depth));
        // Use the standard textured GUI shader with explicit alpha-mask assets.
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderColor(1,1,1,1);
        for(RuneDraw rune:runes){
            RenderSystem.setShaderTexture(0,GLYPHS[rune.index]);
            float fade=1;
            for(RuneDraw other:runes){
                if(other.depth<=rune.depth)continue;
                float d=(float)Math.hypot(other.center.x-rune.center.x,other.center.y-rune.center.y);
                fade=Math.min(fade,0.08f+0.92f*smooth((d-rune.half)/(rune.half*2)));
            }
            int alpha=Math.round(255*rune.alpha*fade);
            float pulse=0.5f+0.5f*(float)Math.sin(time*2.4f+rune.index);
            glyphQuad(rune,rune.half*1.12f,0xeab95c,alpha/4);
            glyphQuad(rune,rune.half,0x8d602b,Math.round(alpha*(0.90f+0.10f*pulse)));
        }
    }
    private static void glyphQuad(RuneDraw rune,float h,int rgb,int alpha){
        BufferBuilder buffer=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        tex(buffer,rune.center.x-h,rune.center.y-h,rune.center.z,0,0,rgb,alpha);
        tex(buffer,rune.center.x-h,rune.center.y+h,rune.center.z,0,1,rgb,alpha);
        tex(buffer,rune.center.x+h,rune.center.y+h,rune.center.z,1,1,rgb,alpha);
        tex(buffer,rune.center.x+h,rune.center.y-h,rune.center.z,1,0,rgb,alpha);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
    private void ribbonSegment(float ax,float ay,float az,float bx,float by,float bz,float thick,int rgb,int alpha){
        float dx=bx-ax,dz=bz-az;
        float len=(float)Math.sqrt(dx*dx+dz*dz);
        if(len<1e-4f){dx=thick;dz=0;len=thick;}
        float nx=-dz/len*thick,nz=dx/len*thick;
        quad(
            new float[]{ax+nx,ay,az+nz},new float[]{bx+nx,by,bz+nz},
            new float[]{bx-nx,by,bz-nz},new float[]{ax-nx,ay,az-nz},
            rgb,alpha
        );
        quad(
            new float[]{ax,ay+thick,az},new float[]{bx,by+thick,bz},
            new float[]{bx,by-thick,bz},new float[]{ax,ay-thick,az},
            rgb,Math.max(20,alpha-30)
        );
    }

    private void quad(float[] a,float[] b,float[] c,float[] d,int rgb,int alpha){
        if(alpha<=2)return;
        marks.add(new Mark(new float[][]{a,b,c,d},(Math.clamp(alpha,0,255)<<24)|(rgb&0xffffff)));
    }

    private static void emitColor(BufferBuilder buffer,Matrix4f matrix,Mark mark){
        for(float[] p:mark.pts){
            Vector3f v=matrix.transformPosition(p[0],p[1],p[2],new Vector3f());
            buffer.addVertex(v.x,v.y,v.z).setColor(mark.color);
        }
    }
    private static void tex(BufferBuilder buffer,float x,float y,float z,float u,float v,int rgb,int alpha){
        buffer.addVertex(x,y,z).setUv(u,v).setColor((Math.clamp(alpha,0,255)<<24)|(rgb&0xffffff));
    }
    private static float depth(Matrix4f matrix,Mark mark){
        float z=0;
        for(float[] p:mark.pts)z+=matrix.transformPosition(p[0],p[1],p[2],new Vector3f()).z;
        return z/mark.pts.length;
    }
    private static float smooth(float t){
        t=Math.clamp(t,0,1);
        return t*t*(3-2*t);
    }
    private static float fract(float v){return v-(float)Math.floor(v);}
    private static boolean inside(int[] hit,int x,int y){
        return x>=hit[0]&&x<hit[2]&&y>=hit[1]&&y<hit[3];
    }
    private record Mark(float[][] pts,int color){}
    private record RuneDraw(int index,Vector3f center,float half,float alpha,float depth){}
}
