package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.joml.Quaternionf;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

public final class LuteLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation STRAP = ResourceLocation.fromNamespaceAndPath(
            EtherealmsRaces.ID, "textures/item/arcane_lute_strap.png");
    private final ItemStack lute = ModItems.ARCANE_LUTE.get().getDefaultInstance();
    private final LuteArms arms;
    private int preparedFor;
    private Frame preparedFrame;
    private Fit preparedFit;
    private float preparedT;
    private final LuteStrap strap = new LuteStrap();
    private final HumanoidModel<AbstractClientPlayer> outer;

    public LuteLayer(PlayerRenderer parent, net.minecraft.client.resources.PlayerSkin.Model type) {
        super(parent);
        arms = new LuteArms(parent,type == net.minecraft.client.resources.PlayerSkin.Model.SLIM);
        LAYERS.put(type, this);
        outer = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
    }

    private static final java.util.Map<net.minecraft.client.resources.PlayerSkin.Model, LuteLayer> LAYERS =
            new java.util.EnumMap<>(net.minecraft.client.resources.PlayerSkin.Model.class);

    private static long state(AbstractClientPlayer p) {
        if (RaceLayer.PREVIEW != null || p.isSpectator() || !p.isAlive() || !ModItems.isBard(p) || !p.hasData(ModData.LUTE_POSE)) return 0;
        return p.getData(ModData.LUTE_POSE);
    }

    private static float progress(AbstractClientPlayer p, float partial) {
        long value = state(p);
        if (value == 0) return 0;
        float u = net.minecraft.util.Mth.clamp((ModItems.clock(p) - Math.abs(value) + partial) / ModItems.DRAW_TICKS, 0F, 1F);
        if (value < 0) u = 1 - u;
        return u * u * (3 - 2 * u);
    }

    public static boolean occupied(AbstractClientPlayer p) {
        return RaceLayer.PREVIEW==null && !p.isSpectator() && p.isAlive()
                && p.isHolding(ModItems.ARCANE_LUTE.get()) && ModItems.isBard(p);
    }

    private static boolean returning(AbstractClientPlayer p) {
        long value=state(p);
        // Equipment and the pose attachment can arrive one frame apart.
        return value>0 ? !p.isHolding(ModItems.ARCANE_LUTE.get())
                : value<0 && ModItems.clock(p)+value<ModItems.DRAW_TICKS;
    }

    public static boolean handsBusy(AbstractClientPlayer p) {
        return occupied(p) || (returning(p) && progress(p,0)>.27F);
    }

    record Frame(Vector3f center, Quaternionf rotation, float spread) {
        Frame(Vector3f center, Quaternionf rotation) { this(center,rotation,0); }
        Vector3f point(float along, float out) {
            return new Vector3f(0,along,out).rotate(rotation).add(center);
        }
        // Item space: grip Y=13, rim Y=11.6, end block Y=0. Scale 0.84.
        Vector3f heel() { return new Vector3f(-.82F,-1.34F,-.52F).rotate(rotation).add(center); }
        Vector3f base() { return point(-10.91F,-.18F); }
    }

    static float ease(float a,float b,float t) {
        float x=Math.max(0,Math.min(1,(t-a)/(b-a)));
        return x*x*(3-2*x);
    }

    private static Frame frame(float pad,float t) {
        // Reach first, swing past the flank, then settle against the abdomen.
        float u=ease(.07F,.96F,t), arc=(float)Math.sin(Math.PI*u);
        float angle=(float)Math.PI*u, c=(float)Math.cos(angle);
        float radius=5.01F+pad+5.15F*arc;
        float offset=.4F+.1F*u-2.1F*ease(.72F,1,u);
        Vector3f center=new Vector3f(offset*c-radius*arc,5.9F+.65F*u-1.05F*arc,
                offset*arc+radius*c);
        Quaternionf rotation=new Quaternionf().rotateY(-angle)
                .rotateZ((float)Math.toRadians(133-29*u+28*arc)).rotateX(-.09F*arc);
        return new Frame(center,rotation);
    }

    record Fit(float width,float depth,float top,float waist,float drop) {}

    private static Fit fit(AbstractClientPlayer p,float pad) {
        if(RaceLayer.shape(p,"slime")) return new Fit(9.2F,11.4F,-.6F,9.4F,11.5F);
        if(RaceLayer.isDwarf(p)) return new Fit(5.7F+pad,3.2F+pad,-.2F-pad,8.6F,0);
        if(RaceLayer.shape(p,"celestial")) {
            pad=Math.max(pad,1.42F);
            return new Fit(5F+pad,2.95F+pad,-.45F-pad,10,0);
        }
        return new Fit(4.2F+pad,2.14F+pad,-.2F-pad,10,0);
    }

    public static boolean pose(AbstractClientPlayer p, PlayerModel<?> model, float partial) {
        float t=progress(p,partial);
        boolean stow=returning(p);
        if((!occupied(p) && !stow) || t<=0 || p.isInvisible() || RaceLayer.shape(p,"slime") || p.isSleeping()) return false;
        var data=RaceLayer.dataOf(p);
        boolean robot=data!=null && "celestial".equals(data.race());
        if(robot) {
            var racial=RaceModels.model(data);
            if(racial==null || !racial.hasArm(true) || !racial.hasArm(false)) return false;
        } else if(!model.leftArm.visible || !model.rightArm.visible) return false;
        boolean slim=p.getSkin().model()==net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        var layer=LAYERS.get(p.getSkin().model());
        if(layer==null || layer.getParentModel()!=model) {
            layer=null;
            for(var candidate:LAYERS.values()) if(candidate.getParentModel()==model) layer=candidate;
            if(layer==null) return false;
        }
        var motion=LuteMotion.of(p);
        motion.sample(p,partial,ease(.55F,.98F,t));
        float pad=layer.padding(p);
        layer.preparedFor=p.getId();
        layer.preparedT=t;
        layer.preparedFit=fit(p,pad);
        layer.preparedFrame=frame(layer.preparedFit.depth-2.14F,t);
        layer.preparedFrame=fitReach(model,layer.preparedFrame,t,slim,layer.preparedFit);
        if(stow && state(p)<0) toss(layer.preparedFrame,layer.preparedFit,t);
        motion.body(model);
        motion.carry(layer.preparedFrame,false);
        layer.arms.align(model,layer.preparedFrame,t,slim,motion,p.tickCount+partial);
        return true;
    }

    static boolean replacesArms(AbstractClientPlayer p, PlayerModel<?> model) {
        for(var layer:LAYERS.values())
            if(layer.getParentModel()==model && layer.preparedFrame!=null && layer.preparedFor==p.getId())
                return model.leftArm.skipDraw && (occupied(p) || returning(p));
        return false;
    }

    // Fit the shared instrument, not the limb lengths. Keep the original draw
    // path until the instrument clears the flank; use the same frame for strap.
    private static Frame fitReach(PlayerModel<?> model, Frame f, float t, boolean slim, Fit fit) {
        float w=ease(.70F,.98F,t);
        if(w<=0) return f;
        Vector3f l=LuteArms.shoulder(model,model.leftArm,slim), r=LuteArms.shoulder(model,model.rightArm,slim);
        float ll=6F*model.leftArm.yScale, rl=6F*model.rightArm.yScale;
        float spread=Math.min(2F,Math.max(0,(l.x-r.x)*.5F-6F));
        float best=Float.POSITIVE_INFINITY;
        Vector3f chosen=new Vector3f(f.center);
        for(int x=-3;x<=3;x++) for(int y=-4;y<=2;y++) for(int z=-1;z<=1;z++) {
            Vector3f c=new Vector3f(f.center).add(x*.65F,y*.65F,z*.55F);
            Frame candidate=new Frame(c,f.rotation,spread);
            float a=LuteArms.contact(candidate,true).distance(l)/(1.5F*ll);
            float b=LuteArms.contact(candidate,false).distance(r)/(1.5F*rl);
            // Keep the back of the bowl in front of the chest, including armor.
            float collision=0;
            for(float along=-10;along<=-1;along+=3) {
                Vector3f bowl=candidate.point(along,-2.8F);
                if(Math.abs(bowl.x)<fit.width && bowl.y>fit.top && bowl.y<fit.waist)
                    collision+=Math.max(0,bowl.z+fit.depth);
            }
            float score=collision*collision*.2F+(a-.91F)*(a-.91F)+(b-.93F)*(b-.93F)
                    + 10F*(Math.max(0,a-.94F)*Math.max(0,a-.94F)+Math.max(0,b-.94F)*Math.max(0,b-.94F))
                    + .003F*(x*x+y*y+z*z);
            if(score<best){best=score;chosen.set(c);}
        }
        return new Frame(new Vector3f(f.center).lerp(chosen,w),f.rotation,spread*w);
    }

    // Keep the signed server clock and the existing draw path. Only the return
    // gets an extra lift, clearance at the hip and a damped landing.
    private static void toss(Frame f,Fit fit,float t) {
        float u=1-t;
        float kick=ease(0,.18F,u)*(1-ease(.18F,.54F,u));
        float arc=(float)Math.sin(Math.PI*u);
        float settle=ease(.70F,.89F,u)*(1-ease(.89F,1,u));
        float reach=Math.min(1.5F,fit.width/4.5F);
        f.center.add(-reach*arc*arc,-.84F*kick-.55F*arc*arc+.28F*settle,.32F*settle);
        f.rotation.rotateZ(.10F*kick-.065F*settle).rotateX(-.075F*arc*arc);
    }

    public static void onHand(net.neoforged.neoforge.client.event.RenderHandEvent e) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || !mc.options.getCameraType().isFirstPerson()) return;
        if (BardRecitalFx.externalView() && handsBusy(p)) {
            e.setCanceled(true);
            return;
        }
        if (!handsBusy(p)) {
            if (e.getItemStack().is(ModItems.ARCANE_LUTE.get()) && !p.isHolding(ModItems.ARCANE_LUTE.get()))
                e.setCanceled(true);
            return;
        }
        e.setCanceled(true);
        LuteLayer layer = LAYERS.get(p.getSkin().model());
        if (layer == null) return;
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        float pt = e.getPartialTick();
        float t = progress(p,pt);
        if (t <= .22F) return;
        PoseStack ps = e.getPoseStack();
        var buffers = e.getMultiBufferSource();
        int light = e.getPackedLight();
        ps.pushPose();
        try {
            // Player view looks over the rear bowl. The neck heel is the hidden sling anchor.
            float lift=ease(.22F,.94F,t), approach=1-lift;
            float scale=.70F;
            ps.translate(.022F+.32F*approach,-.36F-.71F*approach,-.62F-.12F*approach);
            ps.scale(-scale,-scale,scale);
            // With X/Y flipped, the OBJ's +Y fingerboard projects up-left at ~25°.
            // Keep the -Z bowl facing the eye as the heel settles.
            Frame view=new Frame(new Vector3f(),new Quaternionf()
                    .rotateX(-.65F-.24F*approach).rotateY(3.35F-.65F*approach)
                    .rotateZ(2.045F-.24F*approach));
            var motion=LuteMotion.of(p);
            motion.sample(p,pt,lift);
            motion.carry(view,true);
            if(returning(p)) {
                float impulse=ease(0,.16F,1-t)*ease(.45F,.84F,t);
                view.center.y-=.8F*impulse;
                view.rotation.rotateZ(.1F*impulse);
            }
            // Apply carrying and stow rotations around the support, not the OBJ origin.
            view.center.sub(view.heel().sub(view.center));
            float now=p.tickCount+pt;
            layer.instrument(ps,buffers,light,p,view,now);
        } finally {
            ps.popPose();
        }
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p,
                       float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (p.isInvisible() || state(p)==0) return;
        boolean prepared=preparedFrame!=null && preparedFor==p.getId() && getParentModel().leftArm.skipDraw;
        float t=prepared ? preparedT : progress(p,partial);
        Fit fit=prepared ? preparedFit : fit(p,padding(p));
        Frame f=prepared ? preparedFrame : frame(fit.depth-2.14F,t);
        if(!prepared && state(p)<0 && t>0) toss(f,fit,t);
        preparedFrame=null;
        ps.pushPose();
        try {
            var body=getParentModel().body;
            if(fit.drop>0) {
                ps.translate(0,fit.drop/16,0);
            } else {
                body.translateAndRotate(ps);
                // Body proportions affect the sling, never the instrument.
                if(RaceLayer.isDwarf(p)) ps.scale(1/body.xScale,1/body.yScale,1/body.zScale);
            }
            strap.render(ps,buffers.getBuffer(RenderType.entityCutoutNoCull(STRAP)),light,p,fit,
                    ease(.07F,.96F,t),partial,f.heel(),f.base());
            instrument(ps,buffers,light,p,f,p.tickCount+partial);
            if (prepared) arms.draw(ps,buffers,p,light,false,null);
        } finally {
            ps.popPose();
        }
    }

    private void instrument(PoseStack ps,MultiBufferSource buffers,int light,AbstractClientPlayer p,Frame f,float now) {
        ps.pushPose();
        ps.translate(f.center.x/16,f.center.y/16,f.center.z/16);
        ps.mulPose(f.rotation);
        ps.scale(.84F,.84F,.84F);
        Minecraft.getInstance().getItemRenderer().renderStatic(lute,ItemDisplayContext.NONE,
                light,OverlayTexture.NO_OVERLAY,ps,buffers,p.level(),p.getId());
        if(occupied(p)) {
            LuteMotion.of(p).strings(ps,buffers,now);
            BardRecitalFx.soundboard(ps,buffers,p);
        }
        ps.popPose();
    }

    private float padding(AbstractClientPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.isEmpty()) return .25F;
        if (chest.is(Items.ELYTRA)) return 1.5F;
        var armor = IClientItemExtensions.of(chest).getHumanoidArmorModel(player, chest, EquipmentSlot.CHEST, outer);
        if (armor == outer || armor == null) return 1F;
        // Read inflated cube vertices in torso space, including nested custom armor parts.
        ModelPart body = armor.body;
        PoseStack local = new PoseStack();
        local.mulPose(com.mojang.math.Axis.XP.rotation(-body.xRot));
        local.mulPose(com.mojang.math.Axis.YP.rotation(-body.yRot));
        local.mulPose(com.mojang.math.Axis.ZP.rotation(-body.zRot));
        local.translate(-body.x / 16, -body.y / 16, -body.z / 16);
        Bounds bounds = new Bounds();
        body.visit(local, (pose, path, index, cube) -> cube.compile(pose, bounds, 0, 0, -1));
        return bounds.pad;
    }

    private static final class Bounds implements VertexConsumer {
        float pad = .25F;
        public VertexConsumer addVertex(float x, float y, float z) {
            pad = Math.max(pad, Math.max(Math.abs(z) * 16 - 2, Math.max(Math.abs(x) * 16 - 4, -y * 16)));
            return this;
        }
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        public VertexConsumer setUv(float u, float v) { return this; }
        public VertexConsumer setUv1(int u, int v) { return this; }
        public VertexConsumer setUv2(int u, int v) { return this; }
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
