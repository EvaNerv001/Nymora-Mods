package br.com.nymora.events.tavernclient;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Local camera controls for the player currently participating in the physical tavern duel. */
public final class TavernCamera {
    private static final int TRANSITION_TICKS=12;
    private static final float FOV=65f, YAW_LIMIT=58f, PITCH_UP=24f, PITCH_DOWN=34f;
    private static boolean active;
    private static int ticks;
    private static CameraType previousType;
    private static float anchorYaw,anchorPitch;

    public static void tick(){
        Minecraft mc=Minecraft.getInstance();
        boolean playing=TavernHud.active()&&mc.player!=null&&mc.player.isAlive();
        if(playing&&!active){
            active=true;ticks=0;previousType=mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }else if(!playing&&active){
            restore(mc);return;
        }
        if(!active)return;
        if(mc.options.getCameraType()!=CameraType.FIRST_PERSON)mc.options.setCameraType(CameraType.FIRST_PERSON);
        if(ticks<TRANSITION_TICKS+2)ticks++;
        if(ticks==TRANSITION_TICKS+2&&mc.player!=null){
            anchorYaw=mc.player.getYRot();anchorPitch=mc.player.getXRot();
        }else if(ticks>TRANSITION_TICKS+2&&mc.player!=null){
            // Apply limits to the real player angles so vanilla picking and rendered view stay aligned.
            float yaw=anchorYaw+Mth.clamp(Mth.wrapDegrees(mc.player.getYRot()-anchorYaw),-YAW_LIMIT,YAW_LIMIT);
            float pitch=Mth.clamp(mc.player.getXRot(),anchorPitch-PITCH_UP,anchorPitch+PITCH_DOWN);
            mc.player.setYRot(yaw);mc.player.setXRot(Mth.clamp(pitch,-89f,89f));
            mc.player.setYHeadRot(yaw);
        }
    }

    public static void fov(ViewportEvent.ComputeFov event){
        Minecraft mc=Minecraft.getInstance();
        if(!active||mc.player==null||event.getCamera().getEntity()!=mc.player)return;
        float t=Mth.clamp((float)((ticks+event.getPartialTick())/TRANSITION_TICKS),0f,1f);
        t=t*t*(3f-2f*t);
        event.setFOV(Mth.lerp(t,(float)event.getFOV(),FOV));
    }

    public static void hideVanillaLayers(RenderGuiLayerEvent.Pre event){
        if(!active)return;
        var layer=event.getName();
        if(layer.equals(VanillaGuiLayers.HOTBAR)||layer.equals(VanillaGuiLayers.EXPERIENCE_BAR)
            ||layer.equals(VanillaGuiLayers.PLAYER_HEALTH)||layer.equals(VanillaGuiLayers.ARMOR_LEVEL)
            ||layer.equals(VanillaGuiLayers.FOOD_LEVEL)||layer.equals(VanillaGuiLayers.VEHICLE_HEALTH))event.setCanceled(true);
    }

    private static void restore(Minecraft mc){
        if(previousType!=null)mc.options.setCameraType(previousType);
        previousType=null;active=false;ticks=0;
    }
    private TavernCamera(){}
}
