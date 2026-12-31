package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.network.NagaBitePacket;
import java.util.WeakHashMap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.monster.Spider;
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

    private enum Site {
        CHEEK(.185f), FLANK(.31f), ABDOMEN(.29f), SMALL(.15f), CHEST(.25f), SURFACE(.28f);
        final float maxSize;
        Site(float maxSize) { this.maxSize=maxSize; }

        static Site of(LivingEntity e) {
            EntityType<?> t=e.getType();
            if(e instanceof Spider) return ABDOMEN;
            if(e instanceof AbstractHorse || t==EntityType.COW || t==EntityType.MOOSHROOM || t==EntityType.PIG
                || t==EntityType.SHEEP || t==EntityType.GOAT || t==EntityType.POLAR_BEAR || t==EntityType.PANDA
                || t==EntityType.RAVAGER || t==EntityType.HOGLIN || t==EntityType.ZOGLIN || t==EntityType.SNIFFER
                || t==EntityType.WOLF || t==EntityType.FOX || t==EntityType.CAT || t==EntityType.OCELOT
                || t==EntityType.TURTLE || t==EntityType.DOLPHIN || t==EntityType.AXOLOTL) return FLANK;
            if(e instanceof AbstractFish || t==EntityType.BEE || t==EntityType.CHICKEN || t==EntityType.PARROT
                || t==EntityType.RABBIT || t==EntityType.BAT || t==EntityType.FROG || t==EntityType.SILVERFISH
                || t==EntityType.ENDERMITE || t==EntityType.ALLAY || t==EntityType.ARMADILLO) return SMALL;
            if(t==EntityType.CREEPER || t==EntityType.IRON_GOLEM || t==EntityType.SNOW_GOLEM
                || t==EntityType.VILLAGER || t==EntityType.WANDERING_TRADER || t==EntityType.WITCH
                || t==EntityType.PILLAGER || t==EntityType.VINDICATOR || t==EntityType.EVOKER) return CHEST;
            if(t==EntityType.PLAYER || t==EntityType.ZOMBIE || t==EntityType.HUSK || t==EntityType.SKELETON
                || t==EntityType.WITHER_SKELETON || t==EntityType.STRAY || t==EntityType.DROWNED
                || t==EntityType.ENDERMAN || t==EntityType.BOGGED) return CHEEK;
            return SURFACE;
        }
    }

    static void start(LivingEntity target,int phase) {
        EntityType<?> type=target.getType();
        // Só o clarão de contato nos chefes. A regra não altera dano nem efeitos de jogo.
        if(type==EntityType.WARDEN || type==EntityType.WITHER || type==EntityType.ENDER_DRAGON) return;
        Site site=Site.of(target);
        int x=phase==NagaBitePacket.FANG_LEFT ? 1 : phase==NagaBitePacket.FANG_RIGHT ? -1 : 0;
        int z=x!=0 ? 0 : phase==NagaBitePacket.FANG_BACK ? 1 : -1;
        // Nos quadrúpedes, evitar o focinho e escolher a lateral larga do tronco.
        if(site==Site.FLANK || site==Site.ABDOMEN || site==Site.SMALL) {
            if(x==0) x=z;
            z=0;
        }
        marks.put(target,new Mark(target.tickCount,x,z,site));
    }

    private static final class Mark {
        final int tick,x,z;
        int face=-1;
        final Site site;
        Mark(int tick,int x,int z,Site site) { this.site=site; this.tick=tick; this.x=x; this.z=z; }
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
            if(m.site==Site.CHEEK && !e.isBaby() && getParentModel() instanceof HumanoidModel<?> human) {
                if(!human.head.visible) return;
                human.head.translateAndRotate(ps);
                // A frente da cabeça vanilla fica em Z=-4. A marca fica abaixo dos olhos.
                boolean hat=e instanceof net.minecraft.world.entity.player.Player player
                    && player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.HAT);
                float depth=!e.getItemBySlot(EquipmentSlot.HEAD).isEmpty()?5.05f:hat?4.54f:4.04f;
                int cheek=m.x!=0 ? m.x : m.z;
                ps.translate(cheek*2.24f/16,-1.55f/16,-depth/16);
                size=m.site.maxSize;
            } else {
                // Localizar a superfície no modelo animado, sem usar a caixa de colisão como pele.
                if(!getParentModel().getClass().getName().startsWith("net.minecraft.client.model.")) return;
                Surface s=new Surface(m,e.getBbHeight());
                getParentModel().renderToBuffer(new PoseStack(),s,light,OverlayTexture.NO_OVERLAY,-1);
                if(s.size==0) { m.face=-1; return; }
                m.face=s.selected;
                // SheepFurModel infla 1,75 px. O slime tem uma casca de 8 px sobre o núcleo de 6.
                float pad=0;
                if(e instanceof Sheep sheep && !sheep.isSheared()) pad=1.75f/16*(e.isBaby()?.5f:1);
                if(e.getType()==EntityType.SLIME) pad=1f/16;
                s.center.fma(pad,s.normal);
                ps.translate(s.center.x,s.center.y,s.center.z);
                size=s.size;
                // Separar guinada e inclinação evita virar a textura de cabeça para baixo nas costas.
                ps.mulPose(com.mojang.math.Axis.YP.rotation((float)Math.atan2(-s.normal.x,-s.normal.z)));
                ps.mulPose(com.mojang.math.Axis.XP.rotation((float)Math.asin(Math.clamp(s.normal.y,-1f,1f))));
            }

            VertexConsumer v=buffers.getBuffer(RenderType.entityTranslucent(TEX));
            float u=(frame%4)*.25f,w=(frame/4)*.25f,h=size*.5f;
            // Espelhar apenas U. As gotas sempre descem, inclusive na bochecha oposta.
            boolean mirror=(m.x!=0 ? m.x : m.z)>0;
            float left=mirror?u+.25f:u, right=mirror?u:u+.25f;
            point(ps,v,-h,-h,left,w,alpha);
            point(ps,v,-h,h,left,w+.25f,alpha);
            point(ps,v,h,h,right,w+.25f,alpha);
            point(ps,v,h,-h,right,w,alpha);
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
        Surface(Mark mark,float height) {
            this.mark=mark;
            chest=1.501f-height*(mark.site==Site.CHEST?.52f:.61f);
        }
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
                    // Área e menor dimensão favorecem troncos em vez de patas, asas e barbatanas.
                    if(mark.site==Site.FLANK || mark.site==Site.SMALL || mark.site==Site.ABDOMEN) {
                        value=width*height*span*facing;
                        if(mark.site==Site.ABDOMEN && cz<.14f) value*=.1f;
                    } else if(mark.site==Site.CHEST) {
                        value=span+width*height-2*Math.abs(cy-chest)-Math.abs(cx*mark.z-cz*mark.x);
                    }
                    if(value>score) {
                        score=value; selected=vertex; normal.set(b);
                        center.set(cx,cy,cz).fma(.004f,b);
                        size=Math.min(mark.site.maxSize,span*.72f);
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
