package br.com.nymora.events.tavernclient;

import br.com.nymora.events.DrinkMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** Skin-textured, two-bone arms. The prop is visual only and never occupies an inventory slot. */
public final class TavernDrinkRendering {
    private record Arm(ModelPart upper,ModelPart lower,ModelPart sleeveUpper,ModelPart sleeveLower){}
    private static final java.util.Set<net.minecraft.core.Direction> SIDES=java.util.EnumSet.of(
        net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.WEST);
    private static final Arm[] ARMS={build(false,false),build(true,false),build(false,true),build(true,true)};
    private static ItemStack prop(boolean empty,String cue){
        String id=cue.startsWith("draw_")?"carta_"+cue.substring(5):cue.startsWith("play_")?"carta_"+cue.substring(5):empty?"taca_vazia":"taca_cheia";
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nymora_events",id)));
    }

    private static ModelPart.Cube cube(int u,int v,float x,int width,float inflate,java.util.Set<net.minecraft.core.Direction> faces){
        // Split at the elbow: inflate sideways/depth only so upper and lower
        // sleeve shells meet cleanly instead of overlapping by half a pixel.
        return new ModelPart.Cube(u,v,x,-2,-2,width,6,4,inflate,0,inflate,false,64,64,faces);
    }
    /**
     * One six-pixel half of the arm. A plain half-height box would take its end caps from the
     * middle of the skin's side strip: on the forearm that put a strip of sleeve/arm side pixels
     * on the fist (the white-blue tip). Caps now come from the skin's real cap texels: the
     * shoulder top on the upper half, the hand bottom on the lower half; inner caps are hidden.
     */
    private static ModelPart segment(int u,int v,float x,int width,float inflate,boolean lower,boolean sleeve){
        var cubes=new java.util.ArrayList<ModelPart.Cube>();
        if(!lower){
            var faces=java.util.EnumSet.copyOf(SIDES);faces.add(net.minecraft.core.Direction.DOWN);
            if(!sleeve)faces.add(net.minecraft.core.Direction.UP); // closes the elbow on the bare arm
            cubes.add(cube(u,v,x,width,inflate,faces));
        }else{
            cubes.add(cube(u,v+6,x,width,inflate,SIDES));
            cubes.add(cube(u,v,x,width,inflate,java.util.EnumSet.of(net.minecraft.core.Direction.UP)));
        }
        return new ModelPart(cubes,java.util.Map.of());
    }
    private static Arm build(boolean slim,boolean left){
        int w=slim?3:4;
        // Vanilla skin UVs; each segment retains the original six-pixel side strip.
        int u=left?32:40,v=left?48:16,su=left?48:40,sv=left?48:32;
        float x=left?-1:1-w;
        return new Arm(segment(u,v,x,w,0,false,false),segment(u,v,x,w,0,true,false),
            segment(su,sv,x,w,.25f,false,true),segment(su,sv,x,w,.25f,true,true));
    }
    private static Arm arm(boolean slim,boolean left){return ARMS[(left?2:0)+(slim?1:0)];}
    public static void layers(EntityRenderersEvent.AddLayers event){
        for(PlayerSkin.Model skin:event.getSkins()){
            PlayerRenderer renderer=event.getSkin(skin);
            if(renderer!=null)renderer.addLayer(new DrinkLayer(renderer,skin==PlayerSkin.Model.SLIM));
        }
    }
    public static void hand(RenderHandEvent event){
        var player=Minecraft.getInstance().player;
        if(player==null)return;
        var motion=TavernDrinkState.pose(player,event.getPartialTick());
        if(motion==null)return;
        // The animation supplies its own main arm; suppress the vanilla offhand
        // too so its independently posed sleeve cannot overlap the animated hand.
        if(event.getHand()!=InteractionHand.MAIN_HAND){event.setCanceled(true);return;}
        TavernDrinkState.debug(player,motion,"first-person");
        event.setCanceled(true);
        boolean left=player.getMainArm()==HumanoidArm.LEFT;
        PoseStack p=event.getPoseStack();p.pushPose();
        if(motion.animation().equals("defeat")){
            // The view itself slumps (TavernCamera.angles); in first person the arms simply sink
            // onto the table and out of sight instead of swinging with the falling torso.
            float fall=Math.max(0,Math.min(1,(motion.time()-1.1f)/.9f));
            p.translate(0,-fall*fall*.85f,fall*.15f);
        }else{applyBone(p,motion.root());applyBone(p,motion.body());applyBone(p,motion.camera());}
        vanillaFirstPersonArm(p,left,event.getSwingProgress(),event.getEquipProgress());
        // Vanilla's hand model pivot, in pixels. The event runs before vanilla applies these transforms.
        p.translate(left?5f/16:-5f/16,2f/16,0);
        draw(player,player.getSkin().model()==PlayerSkin.Model.SLIM,left,motion,p,event.getMultiBufferSource(),event.getPackedLight(),false,true);
        p.popPose();
    }
    private static void vanillaFirstPersonArm(PoseStack p,boolean left,float swing,float equip){
        float sign=left?-1:1,root=(float)Math.sqrt(swing);
        float x=-.3f*(float)Math.sin(root*(float)Math.PI);
        float y=.4f*(float)Math.sin(root*(float)(Math.PI*2));
        float z=-.4f*(float)Math.sin(swing*(float)Math.PI);
        p.translate(sign*(x+.64000005f),y-.6f+equip*-.6f,z-.71999997f);
        p.mulPose(Axis.YP.rotationDegrees(sign*45));
        float sinRoot=(float)Math.sin(root*(float)Math.PI),sinSwing=(float)Math.sin(swing*swing*(float)Math.PI);
        p.mulPose(Axis.YP.rotationDegrees(sign*sinRoot*70));
        p.mulPose(Axis.ZP.rotationDegrees(sign*sinSwing*-20));
        p.translate(sign*-1,3.6f,3.5f);
        p.mulPose(Axis.ZP.rotationDegrees(sign*120));
        p.mulPose(Axis.XP.rotationDegrees(200));
        p.mulPose(Axis.YP.rotationDegrees(sign*-135));
        p.translate(sign*5.6f,0,0);
    }
    private static void applyBone(PoseStack p,DrinkMotion.Bone b){
        p.translate(b.px()/16f,b.py()/16f,b.pz()/16f);
        p.mulPose(Axis.ZP.rotationDegrees(b.z()));p.mulPose(Axis.YP.rotationDegrees(b.y()));p.mulPose(Axis.XP.rotationDegrees(b.x()));
    }
    private static void draw(AbstractClientPlayer player,boolean slim,boolean left,DrinkMotion.Pose m,PoseStack p,MultiBufferSource buffers,int light,boolean applyBody,boolean attachProp){
        if(applyBody){applyBone(p,m.root());applyBone(p,m.body());}
        DrinkMotion.Bone arm=m.arm(left);
        Arm a=arm(slim,left);
        RenderType baseType=RenderType.entityCutoutNoCull(player.getSkin().texture());
        // Skins use binary-alpha overlays; the translucent pass can blend the sleeve
        // against the base arm and leave a pale fringe. Vanilla skin layers are cutout.
        RenderType sleeveType=baseType;
        boolean sleeve=player.isModelPartShown(left?net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE:net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE);
        p.pushPose();
        p.translate(arm.px()/16f,arm.py()/16f,arm.pz()/16f);
        p.mulPose(Axis.ZP.rotationDegrees(arm.z()));
        p.mulPose(Axis.YP.rotationDegrees(arm.y()));
        p.mulPose(Axis.XP.rotationDegrees(arm.x()));
        // BufferSource may close the previous render type when another is requested.
        a.upper.render(p,buffers.getBuffer(baseType),light,OverlayTexture.NO_OVERLAY);
        if(sleeve)a.sleeveUpper.render(p,buffers.getBuffer(sleeveType),light,OverlayTexture.NO_OVERLAY);
        p.translate(0,6f/16,0);
        p.mulPose(Axis.XP.rotationDegrees(m.elbow(left)));
        a.lower.render(p,buffers.getBuffer(baseType),light,OverlayTexture.NO_OVERLAY);
        if(sleeve)a.sleeveLower.render(p,buffers.getBuffer(sleeveType),light,OverlayTexture.NO_OVERLAY);
        if(attachProp&&m.holding()){
            p.translate((left?.02:-.02),4f/16,-.085);
            DrinkMotion.Bone grip=m.grip(left);
            p.translate(grip.px()/16f,grip.py()/16f,grip.pz()/16f);
            p.mulPose(Axis.ZP.rotationDegrees(grip.z()));p.mulPose(Axis.YP.rotationDegrees(grip.y()));p.mulPose(Axis.XP.rotationDegrees(grip.x()));
            // Wrist remains attached; counter-rotation keeps the goblet upright until sipping.
            p.mulPose(Axis.XP.rotationDegrees(-m.elbow(left)-arm.x()));
            p.mulPose(Axis.YP.rotationDegrees(-arm.y()));
            p.mulPose(Axis.ZP.rotationDegrees(-arm.z()));
            p.mulPose(Axis.XP.rotationDegrees(m.cupTilt()));
            p.mulPose(Axis.ZP.rotationDegrees(180));
            p.translate(0,.025,0);
            float itemScale=TavernDrinkState.cue(player).startsWith("play_")||TavernDrinkState.cue(player).startsWith("draw_")?.34f:.36f;
            p.scale(itemScale,itemScale,itemScale);
            Minecraft.getInstance().getItemRenderer().renderStatic(prop(m.empty(),TavernDrinkState.cue(player)),ItemDisplayContext.NONE,light,
                OverlayTexture.NO_OVERLAY,p,buffers,player.level(),player.getId());
        }
        p.popPose();
    }
    private static final class DrinkLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>>{
        private final boolean slim;
        DrinkLayer(PlayerRenderer renderer,boolean slim){super(renderer);this.slim=slim;}
        @Override public void render(PoseStack p,MultiBufferSource buffers,int light,AbstractClientPlayer player,
                float limbSwing,float limbAmount,float partial,float age,float yaw,float pitch){
            var m=TavernDrinkState.pose(player,partial);
            if(m==null)return;
            TavernDrinkState.debug(player,m,"third-person");
            boolean mainLeft=player.getMainArm()==HumanoidArm.LEFT;
            for(boolean left:new boolean[]{true,false}){
                ModelPart shoulder=left?getParentModel().leftArm:getParentModel().rightArm;
                p.pushPose();applyBone(p,m.root());applyBone(p,m.body());
                p.translate(shoulder.x/16f,shoulder.y/16f,shoulder.z/16f);
                draw(player,slim,left,m,p,buffers,light,false,left==mainLeft);p.popPose();
            }
        }
    }
    private TavernDrinkRendering(){}
}
