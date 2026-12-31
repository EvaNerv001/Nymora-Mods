package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.network.NagaBitePacket;
import java.util.WeakHashMap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

/** Dois furos e filetes emissivos no próprio alvo. Apenas visual, sem reaplicar veneno. */
public final class VenomMarkLayer<T extends LivingEntity,M extends EntityModel<T>> extends RenderLayer<T,M> {
    private static final ResourceLocation TEX=ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"textures/effect/naga_bite.png");
    private static final WeakHashMap<LivingEntity,Mark> marks=new WeakHashMap<>();
    private static final int LIFE=200;

    private VenomMarkLayer(LivingEntityRenderer<T,M> renderer) { super(renderer); }

    public static <E extends LivingEntity,A extends EntityModel<E>> void attach(LivingEntityRenderer<E,A> renderer) {
        renderer.addLayer(new VenomMarkLayer<>(renderer));
    }

    static void start(LivingEntity target,int phase) {
        int x=phase==NagaBitePacket.FANG_LEFT ? 1 : phase==NagaBitePacket.FANG_RIGHT ? -1 : 0;
        int z=x!=0 ? 0 : phase==NagaBitePacket.FANG_BACK ? 1 : -1;
        marks.put(target,new Mark(target.tickCount,x,z));
    }

    private static final class Mark {
        final int tick,x,z;
        int face=-1;
        Mark(int tick,int x,int z) { this.tick=tick; this.x=x; this.z=z; }
    }

    @Override public void render(PoseStack ps,MultiBufferSource buffers,int light,T e,float swing,float amount,
                                 float pt,float age,float headYaw,float pitch) {
        if(marks.isEmpty()) return;
        Mark m=marks.get(e);
        if(m==null) return;
        float t=e.tickCount-m.tick+pt;
        if(t>=LIFE || !e.isAlive() || e.isRemoved()) { marks.remove(e); return; }
        if(t<0 || e.isInvisible() || RaceLayer.PREVIEW!=null) return;
        int alpha=Math.round(255*Math.min(1,(LIFE-t)/20));
        int frame=((int)t/2)%16;
        ps.pushPose();
        try {
            float size;
            if(getParentModel() instanceof HumanoidModel<?> human) {
                boolean flank=m.x!=0;
                var part=flank ? (m.x>0 ? human.leftArm : human.rightArm) : human.body;
                if(!part.visible) return;
                part.translateAndRotate(ps);
                boolean player=human instanceof PlayerModel<?>;
                float pad=!e.getItemBySlot(EquipmentSlot.CHEST).isEmpty()?1.04f:player?.29f:.04f;
                float depth=(flank?3:2)+pad;
                if(flank && e instanceof net.minecraft.client.player.AbstractClientPlayer p
                    && p.getSkin().model()==net.minecraft.client.resources.PlayerSkin.Model.SLIM) depth-=1;
                ps.translate(m.x*depth/16,(flank?2.7:5.5)/16,m.z*depth/16);
                size=flank?.21f:.32f;
            } else {
                // Localizar a superfície no modelo animado, sem usar a caixa de colisão como pele.
                if(!getParentModel().getClass().getName().startsWith("net.minecraft.client.model.")) return;
                Surface s=new Surface(m,e.getBbHeight());
                getParentModel().renderToBuffer(new PoseStack(),s,light,OverlayTexture.NO_OVERLAY,-1);
                if(s.size==0) { m.face=-1; return; }
                m.face=s.selected;
                ps.translate(s.center.x,s.center.y,s.center.z);
                size=s.size;
                ps.mulPose(new org.joml.Quaternionf().rotationTo(0,0,-1,s.normal.x,s.normal.y,s.normal.z));
            }
            if(getParentModel() instanceof HumanoidModel<?>)
                ps.mulPose(com.mojang.math.Axis.YP.rotation((float)Math.atan2(-m.x,-m.z)));
            VertexConsumer v=buffers.getBuffer(RenderType.entityTranslucent(TEX));
            float u=(frame%4)*.25f,w=(frame/4)*.25f,h=size*.5f;
            point(ps,v,-h,-h,u,w,alpha);
            point(ps,v,-h,h,u,w+.25f,alpha);
            point(ps,v,h,h,u+.25f,w+.25f,alpha);
            point(ps,v,h,-h,u+.25f,w,alpha);
        } finally { ps.popPose(); }
    }

    private static void point(PoseStack ps,VertexConsumer v,float x,float y,float u,float w,int alpha) {
        v.addVertex(ps.last(),x,y,0).setColor(255,255,255,alpha).setUv(u,w)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(ps.last(),0,0,-1);
    }

    // Somente mobs vanilla marcados. Seleciona a face larga mais próxima do peito no lado atingido.
    private static final class Surface implements VertexConsumer {
        final Mark mark;
        final float chest;
        final Vector3f center=new Vector3f(),a=new Vector3f(),b=new Vector3f(),c=new Vector3f();
        final Vector3f normal=new Vector3f();
        int vertex,selected;
        float score=-Float.MAX_VALUE,size;
        Surface(Mark mark,float height) { this.mark=mark; chest=1.501f-height*.61f; }
        public VertexConsumer addVertex(float x,float y,float z) {
            switch(vertex++&3) {
                case 0 -> a.set(x,y,z);
                case 1 -> b.set(x,y,z);
                case 2 -> c.set(x,y,z);
                case 3 -> {
                    // A face é escolhida no primeiro quadro. Manter o índice durante a caminhada.
                    if(mark.face>=0 && vertex!=mark.face) break;
                    float width=b.distance(a),height=b.distance(c),span=Math.min(width,height);
                    if(span<.045f) break;
                    float cx=(a.x+c.x)*.5f,cy=(a.y+c.y)*.5f,cz=(a.z+c.z)*.5f;
                    b.sub(a); c.sub(a); b.cross(c).normalize();
                    float facing=b.x*mark.x+b.z*mark.z;
                    if(!Float.isFinite(facing) || (mark.face<0 && facing<.65f)) break;
                    float value=cx*mark.x+cz*mark.z-Math.abs(cy-chest)-Math.abs(cx*mark.z-cz*mark.x)+span*.6f;
                    if(value>score) {
                        score=value; selected=vertex; normal.set(b);
                        center.set(cx,cy,cz).fma(.004f,b);
                        size=Math.min(.32f,span*.82f);
                    }
                }
            }
            return this;
        }
        public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        public VertexConsumer setUv(float u,float v){return this;}
        public VertexConsumer setUv1(int u,int v){return this;}
        public VertexConsumer setUv2(int u,int v){return this;}
        public VertexConsumer setNormal(float x,float y,float z){return this;}
    }
}
