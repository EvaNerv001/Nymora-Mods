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
        // Hide vanilla's "press Shift to dismount" notice right after sitting down.
        if(ticks<8)mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(),false);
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
        var shot=TavernCollapse.shot(mc.player,(float)event.getPartialTick());
        if(shot!=null)event.setFOV(shot.fov());
        else{
            float c=TavernCollapse.time((float)event.getPartialTick());
            if(c>=0)event.setFOV(event.getFOV()+Math.sin(c*.23f)*5*Math.min(1,c/20f));
        }
    }

    /**
     * Endgame camera. The player's defeat clip folds the body onto the table, but a first-person
     * view never moved with it, so only the arms swung across the screen. The view now carries the
     * fall: a dizzy sway, a slump toward the table with a small bump on impact, then slow breathing.
     * Victory gets a short lift of the chin. Only angles change; the real rotation is untouched.
     */
    public static void angles(ViewportEvent.ComputeCameraAngles event){
        Minecraft mc=Minecraft.getInstance();
        if(!active||mc.player==null||event.getCamera().getEntity()!=mc.player)return;
        var pose=TavernDrinkState.pose(mc.player,(float)event.getPartialTick());
        if(pose==null)return;
        float s=pose.time();
        if(pose.animation().equals("collapse")){
            var shot=TavernCollapse.shot(mc.player,(float)event.getPartialTick());
            if(shot!=null){event.setYaw(shot.yaw());event.setPitch(shot.pitch());event.setRoll(shot.roll());return;}
            // Still seated: the room swims and the head lolls with the body.
            float grow=Math.min(1,s/24f);
            event.setRoll(event.getRoll()+br.com.nymora.events.DrinkMotion.collapseSway(s)*1.3f);
            event.setYaw(event.getYaw()+(float)Math.sin(s*.21f)*5*grow);
            event.setPitch(event.getPitch()+(float)Math.sin(s*.17f)*4*grow+grow*6);
        }else if(pose.animation().equals("defeat")){
            float sway=s<1.4f?(float)Math.sin(s*7.5f)*(2f+s*4f):0;
            float fall=ease((s-1.25f)/.85f);
            float bump=s>2.1f&&s<2.5f?(float)Math.sin((s-2.1f)/.4f*Math.PI)*-4f:0;
            float breathe=s>2.5f?(float)Math.sin(s*2.2f)*.8f:0;
            event.setPitch(event.getPitch()+fall*(58f-event.getPitch()*.6f)+bump+breathe);
            event.setRoll(event.getRoll()+sway+fall*17f);
            event.setYaw(event.getYaw()+sway*.6f);
        }else if(pose.animation().equals("victory")){
            float lift=(float)Math.sin(Math.min(1,s/2.2f)*Math.PI);
            event.setPitch(event.getPitch()-lift*9f);
            event.setRoll(event.getRoll()+(float)Math.sin(s*5f)*lift*2f);
        }
    }
    private static float ease(float x){x=Mth.clamp(x,0f,1f);return x*x*x;}
    /** Progress of the local player's defeat (0..1) or victory (negative) presentation. */
    public static float outcome(float partial){
        Minecraft mc=Minecraft.getInstance();
        if(!active||mc.player==null)return 0;
        var pose=TavernDrinkState.pose(mc.player,partial);
        if(pose==null)return 0;
        if(pose.animation().equals("defeat"))return Math.max(.001f,Math.min(1,pose.time()/2.1f));
        if(pose.animation().equals("collapse"))return pose.time()<125?0:Math.max(.001f,Math.min(1,(pose.time()-125)/45f));
        if(pose.animation().equals("victory"))return -Math.max(.001f,Math.min(1,pose.time()/1.2f));
        return 0;
    }

    public static void hideVanillaLayers(RenderGuiLayerEvent.Pre event){
        if(!active)return;
        var layer=event.getName();
        if(layer.equals(VanillaGuiLayers.HOTBAR)||layer.equals(VanillaGuiLayers.EXPERIENCE_BAR)
            ||layer.equals(VanillaGuiLayers.PLAYER_HEALTH)||layer.equals(VanillaGuiLayers.ARMOR_LEVEL)
            ||layer.equals(VanillaGuiLayers.FOOD_LEVEL)||(layer.equals(VanillaGuiLayers.CROSSHAIR)&&TavernCollapse.filming(0))||layer.equals(VanillaGuiLayers.VEHICLE_HEALTH))event.setCanceled(true);
    }

    private static void restore(Minecraft mc){
        if(previousType!=null)mc.options.setCameraType(previousType);
        previousType=null;active=false;ticks=0;
    }
    private TavernCamera(){}
}
