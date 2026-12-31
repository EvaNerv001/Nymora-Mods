package br.com.nymora.events.tavernclient;

import br.com.nymora.events.TavernHudSnapshot;
import br.com.nymora.events.TavernScene;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * World-side effects of the duel, only on the participant's client:
 * the gold glow on the selected or aimed cup, and world-to-screen projection for the
 * card balloons. The glow is drawn with ordinary entity render types (no vanilla
 * outline pass), so it survives shader packs, and it looks the same on every cup so
 * it never hints at a drink's strength.
 */
public final class TavernWorldFx {
    private static final ResourceLocation GLOW=ResourceLocation.fromNamespaceAndPath("nymora_events","textures/misc/tavern_glow.png");
    private static final Map<Integer,Float> glow=new HashMap<>();
    private static final Matrix4f view=new Matrix4f(),projection=new Matrix4f();
    private static Vec3 camera=Vec3.ZERO;
    private static boolean captured;
    private static int ticks;

    /** Slot of the cup under the crosshair, or -1. */
    static int aimedSlot(Minecraft mc){
        if(!(mc.hitResult instanceof EntityHitResult hit))return -1;
        String role=TavernScene.prop(hit.getEntity());
        return role!=null&&role.startsWith("nt_cup")&&role.length()==7?role.charAt(6)-'0':-1;
    }
    /** Role of the marked prop under the crosshair ("nt_card", "nt_deck", ...), or null. */
    static String aimedRole(Minecraft mc){
        return mc.hitResult instanceof EntityHitResult hit?TavernScene.prop(hit.getEntity()):null;
    }
    /** Hit box of a slot or prop, found by its marker near the player. */
    private static final Map<String,Entity> PROPS=new HashMap<>();
    private static long propsAt=Long.MIN_VALUE;
    static Entity prop(Minecraft mc,String role){
        if(mc.level==null||mc.player==null)return null;
        // Balloons ask for their anchor every frame; the search runs once per tick per role.
        long now=mc.level.getGameTime();
        if(now!=propsAt){PROPS.clear();propsAt=now;}
        else if(PROPS.containsKey(role)){Entity e=PROPS.get(role);if(e==null||!e.isRemoved())return e;}
        Entity found=search(mc,role);PROPS.put(role,found);return found;
    }
    private static Entity search(Minecraft mc,String role){
        Entity best=null;double bestD=36;
        for(Entity e:mc.level.getEntitiesOfClass(Entity.class,mc.player.getBoundingBox().inflate(6),e->role.equals(TavernScene.prop(e)))){
            double d=e.distanceToSqr(mc.player);if(d<bestD){bestD=d;best=e;}
        }
        return best;
    }
    /** The physical cup currently standing in a slot (cups swap places while shuffling). */
    static Entity cupIn(Minecraft mc,int slot){
        Entity box=prop(mc,"nt_cup"+slot);if(box==null)return null;
        Entity best=null;double bestD=.45*.45;
        for(Entity e:mc.level.getEntitiesOfClass(Display.ItemDisplay.class,box.getBoundingBox().inflate(.6),e->"cupd".equals(TavernScene.prop(e)))){
            double dx=e.getX()-box.getX(),dz=e.getZ()-box.getZ(),d=dx*dx+dz*dz;
            if(d<bestD){bestD=d;best=e;}
        }
        return best;
    }

    public static void tick(TavernHudSnapshot s){
        Minecraft mc=Minecraft.getInstance();ticks++;
        if(!s.active()||mc.level==null){glow.clear();return;}
        boolean open=s.phase()==TavernHudSnapshot.PLAYER||s.phase()==TavernHudSnapshot.SELECTED||s.phase()==TavernHudSnapshot.TARGET;
        Map<Integer,Float> target=new HashMap<>();
        if(open){
            int aimed=aimedSlot(mc);
            if(aimed>=0&&(s.cups()&1<<aimed)!=0){Entity c=cupIn(mc,aimed);if(c!=null)target.put(c.getId(),.45f);}
            if(s.selected()>=0){Entity c=cupIn(mc,s.selected());if(c!=null)target.put(c.getId(),1f);}
        }
        for(var id:target.keySet())glow.putIfAbsent(id,0f);
        glow.replaceAll((id,v)->{
            float goal=target.getOrDefault(id,0f);
            return v+(goal-v)*(goal>v?.22f:.16f);
        });
        glow.values().removeIf(v->v<.01f);
    }

    public static void render(RenderLevelStageEvent event){
        var stage=event.getStage();
        if(stage==RenderLevelStageEvent.Stage.AFTER_LEVEL){
            view.set(event.getModelViewMatrix());projection.set(event.getProjectionMatrix());
            camera=event.getCamera().getPosition();captured=true;return;
        }
        if(stage!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||glow.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();if(mc.level==null)return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        PoseStack pose=event.getPoseStack();
        float pulse=.78f+.22f*(float)Math.sin((ticks+partial)*.16f);
        for(var entry:glow.entrySet()){
            Entity cup=mc.level.getEntity(entry.getKey());
            if(!(cup instanceof Display.ItemDisplay))continue;
            float k=entry.getValue();
            Vec3 at=cup.getPosition(partial);
            var renderer=mc.getEntityRenderDispatcher().getRenderer(cup);
            // Two soft shells around the cup's own geometry: the contour follows the model.
            for(float[] shell:new float[][]{{1.13f,.20f},{1.06f,.34f}}){
                pose.pushPose();
                pose.translate(at.x-cam.x,at.y-cam.y,at.z-cam.z);
                pose.scale(shell[0],shell[0],shell[0]);
                renderer.render(cup,cup.getYRot(),partial,pose,new Tint(buffers,(int)(255*k*shell[1]*pulse)),0xF000F0);
                pose.popPose();
            }
            // Warm light pooled on the table under the cup.
            Entity box=null;
            for(int i=0;i<3&&box==null;i++){Entity b=prop(mc,"nt_cup"+i);if(b!=null&&Math.abs(b.getX()-at.x)<.35&&Math.abs(b.getZ()-at.z)<.35)box=b;}
            double floor=box!=null?box.getY()+.012:at.y-.16;
            float r=(.17f+.03f*pulse)*k;
            pose.pushPose();
            pose.translate(at.x-cam.x,floor-cam.y,at.z-cam.z);
            var m=pose.last();
            VertexConsumer v=buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
            int a=(int)(150*k*pulse);
            quad(v,m,-r,-r,r,r,a);
            buffers.endBatch(RenderType.entityTranslucentEmissive(GLOW));
            pose.popPose();
        }
        buffers.endBatch(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
    }
    private static void quad(VertexConsumer v,PoseStack.Pose m,float x0,float z0,float x1,float z1,int a){
        float[][] c={{x0,z0,0,0},{x0,z1,0,1},{x1,z1,1,1},{x1,z0,1,0}};
        for(float[] p:c)v.addVertex(m,p[0],0,p[1]).setColor(255,196,96,a).setUv(p[2],p[3])
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(m,0,1,0);
    }

    /** Projects a world point to GUI coordinates; null when behind the camera. */
    static float[] toScreen(Vec3 p,int guiW,int guiH){
        if(!captured)return null;
        Vector4f v=new Vector4f((float)(p.x-camera.x),(float)(p.y-camera.y),(float)(p.z-camera.z),1f);
        view.transform(v);projection.transform(v);
        if(v.w<=.05f)return null;
        return new float[]{(v.x/v.w*.5f+.5f)*guiW,(.5f-v.y/v.w*.5f)*guiH};
    }
    static void clear(){glow.clear();}

    /** Redirects an item model into a gold, full-bright translucent pass. */
    private record Tint(MultiBufferSource.BufferSource source,int alpha) implements MultiBufferSource {
        @Override public VertexConsumer getBuffer(RenderType type){
            if(type.format()!=DefaultVertexFormat.NEW_ENTITY||alpha<=0)return Discard.INSTANCE;
            return new Gold(source.getBuffer(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS)),alpha);
        }
    }
    private record Gold(VertexConsumer out,int alpha) implements VertexConsumer {
        public VertexConsumer addVertex(float x,float y,float z){out.addVertex(x,y,z);return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){out.setColor(255,206,112,Math.min(255,alpha));return this;}
        public VertexConsumer setUv(float u,float v){out.setUv(u,v);return this;}
        public VertexConsumer setUv1(int u,int v){out.setUv1(u,v);return this;}
        public VertexConsumer setUv2(int u,int v){out.setUv2(240,240);return this;}
        public VertexConsumer setNormal(float x,float y,float z){out.setNormal(x,y,z);return this;}
    }
    private enum Discard implements VertexConsumer {
        INSTANCE;
        public VertexConsumer addVertex(float x,float y,float z){return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        public VertexConsumer setUv(float u,float v){return this;}
        public VertexConsumer setUv1(int u,int v){return this;}
        public VertexConsumer setUv2(int u,int v){return this;}
        public VertexConsumer setNormal(float x,float y,float z){return this;}
    }
    private TavernWorldFx(){}
}
