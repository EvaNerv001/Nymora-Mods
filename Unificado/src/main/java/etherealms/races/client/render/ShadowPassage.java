package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.data.Customization;
import etherealms.races.network.ShadowTestPacket;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Clip animated faces in portal space, before the world and camera transforms. */
final class ShadowPassage implements VertexConsumer {
    private static final Customization.Data NEUTRAL = new Customization.Data(0,-1,-1,0,-1,0,0,"",true,-1);
    private static final String MODEL = "unholy_summon_shadow";
    private final PoseStack.Pose world;
    private final VertexConsumer out;
    private final float time;
    private final float[][] quad = new float[4][8], polygon = new float[8][8];
    private int count, color, light;
    private float plane;
    private java.util.function.ToDoubleFunction<String> depth;
    private float offset;

    // Mesmo recorte poligonal, com outro plano local e sem a deformacao do Shadow.
    static VertexConsumer slice(PoseStack.Pose pose, VertexConsumer out, float limit,
                                java.util.function.ToDoubleFunction<String> depth) {
        ShadowPassage clip = new ShadowPassage(pose, out, -1, 1);
        clip.plane = limit;
        clip.depth = depth;
        return clip;
    }

    private final float opacity;

    private ShadowPassage(PoseStack.Pose world, VertexConsumer out, float time, float opacity) {
        this.world = world;
        this.out = out;
        this.time = time;
        this.opacity = opacity;
    }

    // Cubic Hermite retiming. Slopes are clip ticks per world tick at each key pose.
    static float clipTime(float t) {
        if (t < 60) return t*.55f;
        if (t < 90) return curve(t,60,90,33,53,.55f,.82f);
        if (t < 130) return curve(t,90,130,53,91,.82f,.7f);
        if (t < 160) return curve(t,130,160,91,103.6f,.7f,.24f);
        if (t < 180) return curve(t,160,180,103.6f,110,.24f,.65f);
        return curve(t,180,200,110,130,.65f,1);
    }

    static float curve(float t,float begin,float end,float a,float b,float in,float out) {
        float u=(t-begin)/(end-begin);
        return a+(b-a)*u*u*(3-2*u)+(end-begin)*u*(1-u)*((1-u)*in-u*out);
    }

    static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, float ticks, float clip, boolean official) {
        if (ticks < 60) return;
        var model = RaceModels.namedModel("demon", MODEL);
        if (model == null) return;
        // Blockbench may prefix the clip when the artist saves the project again.
        String name = model.hasClip("summon_shadow") ? "summon_shadow" : "animation.summon_shadow";
        var anim = BbModel.Anim.clip(name,clip/20,false);
        anim.textureTicks = ticks;
        float scale = ShadowTestPacket.SCALE;
        var local = new PoseStack();
        local.translate(0,-1.84,-ShadowTestPacket.LANDING);
        local.scale(-scale,scale,scale);
        var texture = RaceModels.namedTex("demon", MODEL);
        float alpha = official ? 1 : Mth.clamp((ShadowTestPacket.DURATION-ticks)/6,0,1);
        var type = alpha == 1 ? RenderType.entityCutoutNoCull(texture,false) : RenderType.entityTranslucent(texture);
        var passage = new ShadowPassage(pose.last(), buffers.getBuffer(type), clip, alpha);
        model.render(local, passage, 0xf000f0, OverlayTexture.NO_OVERLAY, NEUTRAL, anim);
        buffers.endBatch(type);
    }

    private float meltAge, bodySize, darkness;

    private static float smooth(float x) {
        x=Mth.clamp(x,0,1);
        return x*x*(3-2*x);
    }

    private static void pool(PoseStack.Pose pose,VertexConsumer v,float age,float size) {
        float radius=size*smooth((age-10)/16)*smooth((40-age)/13);
        if (radius<=0) return;
        float cx=0, cz=-.29f*size;
        float x=0,z=0;
        for (int i=0;i<=72;i++) {
            float a=(i%72)*Mth.TWO_PI/72;
            float r=radius*(.96f+.11f*Mth.sin(3*a+age*.09f)+.08f*Mth.cos(7*a-age*.13f)
                +.035f*Mth.sin(13*a+age*.16f));
            float nx=r*.87f*Mth.cos(a), nz=cz+r*1.17f*Mth.sin(a);
            if (i>0) {
                v.addVertex(pose,cx,.007f,cz).setColor(0xff020105);
                v.addVertex(pose,nx,.007f,nz).setColor(0xff0b0610);
                v.addVertex(pose,x,.007f,z).setColor(0xff0b0610);
                v.addVertex(pose,cx,.007f,cz).setColor(0xff020105);
            }
            x=nx; z=nz;
        }
    }

    static void collapse(PoseStack pose, MultiBufferSource buffers, float age, float size, int light) {
        var model=RaceModels.namedModel("demon",MODEL);
        if (age>=40) return;
        if (age>10) pool(pose.last(),buffers.getBuffer(RenderType.debugQuads()),age,size);
        if (model==null || age>=27) return;
        float s=size*ShadowTestPacket.SCALE;
        var local=new PoseStack();
        local.scale(-s,s,s);
        var type=RenderType.entityTranslucent(RaceModels.namedTex("demon",MODEL));
        var body=new ShadowPassage(pose.last(),buffers.getBuffer(type),-1,1);
        body.meltAge=age;
        body.bodySize=size;
        model.render(local,body,light,OverlayTexture.NO_OVERLAY,NEUTRAL,BbModel.Anim.clip("death",Math.min(1,age/20),false));
    }

    static void retreat(PoseStack pose, MultiBufferSource buffers,float age,float pull) {
        var model=RaceModels.namedModel("demon",MODEL);
        if (model==null || pull>=1) return;
        float s=ShadowTestPacket.SCALE;
        var local=new PoseStack();
        local.translate(0,-.88+.32*pull,-1.25+2.55*pull);
        local.scale(-s,s,s);
        var type=RenderType.entityCutoutNoCull(RaceModels.namedTex("demon",MODEL),false);
        var clip=new ShadowPassage(pose.last(),buffers.getBuffer(type),130,1);
        var anim=BbModel.Anim.clip("recall",age/20,false);
        anim.textureTicks=age;
        model.render(local,clip,0xf000f0,OverlayTexture.NO_OVERLAY,NEUTRAL,anim);
    }

    void part(String name) {
        if (depth != null) { offset = (float)depth.applyAsDouble(name); return; }
        if (time<0) { plane=Float.POSITIVE_INFINITY; return; }
        // Keep the grip readable before the face crosses the same world-space seam.
        boolean reach = name.startsWith("palm") || name.startsWith("finger") || name.startsWith("thumb")
            || name.startsWith("forearm") || name.startsWith("arm_");
        boolean legs=name.startsWith("thigh") || name.startsWith("shin") || name.startsWith("foot") || name.startsWith("toe");
        boolean trunk=name.startsWith("spine") || name.startsWith("chest") || name.startsWith("wing")
            || name.startsWith("web") || name.startsWith("sail") || name.startsWith("Soul");
        float begin = reach ? 33 : name.startsWith("tail") ? 89 : legs ? 83 : name.startsWith("pelvis") ? 78
            : trunk ? 67 : name.startsWith("eye") ? 51 : 52;
        float u = Mth.clamp((time-begin)/(reach ? 10 : 14),0,1);
        plane = -1.15f*(1-u)*(1-u);
    }

    @Override public VertexConsumer addVertex(float x,float y,float z) {
        float[] q=quad[count];
        if (time<0 && meltAge>9) {
            float h=Math.max(0,y/bodySize);
            float flow=Mth.sin(8*x/bodySize+3*z/bodySize)+.55f*Mth.cos(9*z/bodySize);
            float delay=Mth.clamp(4*h+flow,0,6);
            float melt=smooth((meltAge-9-delay)/12);
            darkness=smooth((meltAge-9)/7);
            float spread=melt*(.26f+.06f*flow);
            x+=spread*bodySize*Mth.sin(3*x/bodySize+flow*.22f);
            z+=spread*bodySize*Mth.sin(2*z/bodySize+.4f);
            y=Mth.lerp(melt,y,-.014f);
        }
        q[0]=x; q[1]=y; q[2]=z+offset;
        return this;
    }
    @Override public VertexConsumer setColor(int r,int g,int b,int a) {
        int alpha=(int)(a*opacity);
        if (darkness>0) {
            r=(int)Mth.lerp(darkness,r,3);
            g=(int)Mth.lerp(darkness,g,1);
            b=(int)Mth.lerp(darkness,b,6);
        }
        color=alpha<<24|r<<16|g<<8|b;
        return this;
    }
    @Override public VertexConsumer setUv(float u,float v) {
        quad[count][3]=u; quad[count][4]=v;
        return this;
    }
    @Override public VertexConsumer setUv1(int u,int v) { return this; }
    @Override public VertexConsumer setUv2(int u,int v) { light=u|(v<<16); return this; }
    @Override public VertexConsumer setNormal(float x,float y,float z) {
        float[] q=quad[count];
        q[5]=x; q[6]=y; q[7]=z;
        if (++count==4) { emit(); count=0; }
        return this;
    }
    private void emit() {
        int inside=0;
        for (float[] a:quad) if (a[2]<=plane) inside++;
        if (inside==0) return;
        if (inside==4) {
            for (float[] a:quad) vertex(a);
            return;
        }
        int n=0;
        float[] prev=quad[3];
        for (float[] a:quad) {
            if ((prev[2]<=plane)!=(a[2]<=plane)) {
                float f=(plane-prev[2])/(a[2]-prev[2]);
                float[] cut=polygon[n++];
                for (int j=0;j<8;j++) cut[j]=Mth.lerp(f,prev[j],a[j]);
            }
            if (a[2]<=plane) System.arraycopy(a,0,polygon[n++],0,8);
            prev=a;
        }
        for (int i=1;i+1<n;i++) {
            vertex(polygon[0]); vertex(polygon[i]); vertex(polygon[i+1]); vertex(polygon[i+1]);
        }
    }
    private void vertex(float[] q) {
        out.addVertex(world,q[0],q[1],q[2]).setColor(color).setUv(q[3],q[4])
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(world,q[5],q[6],q[7]);
    }
}
