package br.com.nymora.runas.client;
import br.com.nymora.runas.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;


@Mod(value=Runas.ID,dist=Dist.CLIENT)
public final class RunasClient {
    public static volatile float ambience=1;
    public static float elevation(int id,float partial){
        return Ascension.elevation(id,partial);
    }
    public static float material(int id,float partial){
        return Ascension.material(id,partial);
    }
    public static boolean anchored(int id){return Ascension.anchored(id);}
    public static float castTime(int id){
        return Ascension.actorTime(id,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }
    public static float writing(int id,float partial){
        float t=Ascension.writing(id,partial);return t<160?t/160:0;
    }
    private static CameraType old;
    private static ClientLevel world;
    private static BlockPos center;
    private static float initialYaw,focusYaw;
    private static int remaining;
    
    public RunasClient(IEventBus bus,net.neoforged.fml.ModContainer container){
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT,Visuals.SPEC,"nymora-runas-client.toml");
        bus.addListener(this::renderers);
        bus.addListener(NecklaceLayer::register);
        bus.addListener(CodexAura::registerShader);
        Study.bind(Codex::receive);
        GrimoireVolume.bind(Codex::openVolume);
        RuneNet.bind(m->Minecraft.getInstance().setScreen(new RuneScreen(m)),RunasClient::cinematic);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::layers);
        NeoForge.EVENT_BUS.addListener(this::logout);
        NeoForge.EVENT_BUS.addListener(this::skip);
        NeoForge.EVENT_BUS.addListener(Ascension::render);
        NeoForge.EVENT_BUS.addListener(Passage::hud);
        NeoForge.EVENT_BUS.addListener(Passage::loading);
        NeoForge.EVENT_BUS.addListener(Passage::logout);
        RuneNet.bindFx(Ascension::receive);
        RuneNet.bindBody(ScribePose::sync);
        RuneNet.bindAnchors(AnchorMarks::receive);
    }
    private void skip(InputEvent.Key e){
        var mc=Minecraft.getInstance();
        if(mc.screen==null&&mc.player!=null&&e.getAction()==org.lwjgl.glfw.GLFW.GLFW_PRESS
                &&e.getKey()==org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER)
            Ascension.requestSkip(mc.player.getId());
    }
    private void layers(RenderGuiLayerEvent.Pre e){
        // Suppress HUD layers without mutating hideGui or hiding Passage's post event.
        var mc=Minecraft.getInstance();
        if(mc.screen==null&&(old!=null||mc.player!=null&&Ascension.waking(mc.player.getId())))e.setCanceled(true);
    }
    private void logout(ClientPlayerNetworkEvent.LoggingOut e){
        if(old!=null)restore(Minecraft.getInstance());
        Ascension.clear();
        ScribePose.clearBodies();
        AnchorMarks.clear();
    }
    private static void restore(Minecraft mc){
        var perspective=old;
        old=null;landing=false;world=null;center=null;remaining=0;exiting=false;sampled=false;
        if(perspective!=null)mc.options.setCameraType(perspective);
    }
    public static boolean scribing(){return old!=null&&!travelling&&sample<160;}
    public static float scriptTime(){return sample/160;}
    public static BlockPos origin(){return center;}
    public static float scriptBearing(){return focusYaw;}
    public static float scriptWeight(){return weight()*ScribeShot.envelope(scriptTime());}
    private void renderers(EntityRenderersEvent.RegisterRenderers e){InkScore.load();e.registerBlockEntityRenderer(Runas.CIRCLE_ENTITY.get(),CircleRenderer::new);}
    private static void cinematic(RuneNet.Cinematic c){
        Minecraft mc=Minecraft.getInstance();
        if(c.duration()==0){

            if(mc.screen instanceof RuneScreen s&&s.travelMenu())mc.setScreen(null);
            return;
        }
    }
    private static boolean travelling,landing;
    private static TravelCut cut=TravelCut.FIRST;
    static void extendShot(float duration){
        if(old!=null&&travelling&&!landing&&!exiting)remaining=Math.max(remaining,SpiritPath.deadline((int)Math.ceil(duration)));
    }
    static void land(BlockPos pos,int length){
        var mc=Minecraft.getInstance();
        if(length<=10||exiting||mc.screen!=null||mc.player==null||Visuals.CAMERA.get()==Visuals.Shot.DESATIVADA)return;
        // Avoid a second camera pull-back on a very short return. Keep the seal and skin assembly.
        if(length<=20&&!Ascension.distorted(mc.player.getId()))return;
        begin(pos,length,true);
        landing=true;
    }
    private static float sample,exitBlend,exitDrop,liveDrop;
    private static long exitStart;
    private static float lastZoom,lastPitch,lastYaw,exitZoom,exitPitch,exitYaw;
    private static boolean sampled;

    static void leaveShot(){
        if(old==null||!travelling||!sampled||exiting)return;
        exitDrop=liveDrop;
        exitZoom=lastZoom;
        exitPitch=lastPitch;
        exitYaw=lastYaw;
        exitStart=System.nanoTime();
        exiting=true;
    }
    private static boolean exiting;

    // Called once per Camera.setup so all three axes share one interpolation sample.
    public static void sampleCamera(float partial){
        if(old==null)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||world!=mc.level){sample=160;return;}
        if(landing){
            sample=Ascension.arrivalProgress(mc.player.getId(),partial);
            return;
        }
        if(travelling){
            float t=Ascension.actorTime(mc.player.getId(),partial);
            if(t<0&&!exiting&&sample<139)leaveShot();
            sample=t<0?140:t;
            if(!exiting){
                int id=mc.player.getId();
                liveDrop=weight()*CameraPath.aimDrop(sample,Ascension.elevation(id,partial),Ascension.anchored(id));
            }
        }else sample=Ascension.writing(mc.player.getId(),partial);
        exitBlend=exiting?SpiritPath.smoother((System.nanoTime()-exitStart)/300_000_000f):0;
    }
    static void begin(BlockPos pos,int length,boolean travel){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||Visuals.CAMERA.get()==Visuals.Shot.DESATIVADA)return;
        if(old==null)old=mc.options.getCameraType();
        center=pos;world=mc.level;
        cut=travel?Ascension.cut(mc.player.getId()):TravelCut.FIRST;
        initialYaw=mc.player.getYRot()+(old.isMirrored()?180:0);
        double dx=center.getX()+.5-mc.player.getX(),dz=center.getZ()+.5-mc.player.getZ();
        focusYaw=initialYaw+(dx*dx+dz*dz<.25?0:Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx,dz))-initialYaw));
        if(travel)focusYaw=mc.player.yBodyRot;
        if(!travel){
            float heading=mc.player.getYRot();
            focusYaw=heading+(dx*dx+dz*dz<.25?0:Mth.wrapDegrees(focusYaw-heading));
        }
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        liveDrop=exitDrop=0;travelling=travel;landing=false;sampled=false;exiting=false;sample=0;
        remaining=travel?SpiritPath.deadline(length):length;
    }
    private static float weight(){return Visuals.CAMERA.get()==Visuals.Shot.REDUZIDA?.52f:1;}
    private static float landingShot(){
        var p=Minecraft.getInstance().player;
        if(p!=null&&Ascension.distorted(p.getId()))
            return SpiritPath.smoother(sample/.19f)*SpiritPath.smoother((1-sample)/.13f);
        if(cut.shortTrip())return SpiritPath.smoother(sample/.39f)*SpiritPath.smoother((1-sample)/.39f);
        return Reassembly.shot(sample);
    }
    private static float ruptureShot(){
        var p=Minecraft.getInstance().player;
        return p!=null&&travelling&&!landing&&Ascension.fatal(p.getId())?Rupture.shot(sample)*SpiritPath.smoother((sample-114)/10):0;
    }
    public static float travelRoom(){
        return old!=null&&travelling&&!exiting?lastZoom:0;
    }
    public static float travelDrop(){
        if(old==null||!travelling)return 0;
        if(exiting)return exitDrop*(1-exitBlend);
        if(!landing&&!cut.shortTrip())return Mth.lerp(ruptureShot(),liveDrop,weight()*Rupture.drop(sample));
        if(landing)return weight()*landingShot()*(1.17f-.52f*SpiritPath.smoother(sample/.8f));
        return Mth.lerp(ruptureShot(),cut==TravelCut.FIRST?(.72f-.45f*SpiritPath.smoother((sample-28)/42))*CameraPath.travelWeight(sample):.58f*cut.frame(sample),Rupture.drop(sample))
            *weight()*(exiting?1-exitBlend:1);
    }
    public static float zoom(float value){
        if(old==null)return value;
        float base=old.isFirstPerson()?0:value;
        if(!travelling)return base;
        if(landing)return lastZoom=Mth.lerp(weight()*landingShot(),base,3.62f+.57f*SpiritPath.smoother(sample));
        sampled=true;
        float distance=!cut.shortTrip()?CameraPath.travelZoom(sample,base):
            Mth.lerp(cut.frame(sample),base,cut==TravelCut.RETURN?3.18f:cut==TravelCut.KNOWN?3.68f:4.36f-.75f*SpiritPath.smoother((sample-24)/64));
        return lastZoom=exiting?Mth.lerp(exitBlend,exitZoom,base):
            Mth.lerp(weight(),base,Mth.lerp(ruptureShot(),distance,4.55f+.43f*Rupture.pull(sample)));
    }
    public static float pitch(float pitch){
        if(old==null)return pitch;
        float base=old.isMirrored()?-pitch:pitch;
        if(!travelling)return base;
        if(landing)return Mth.lerp(weight()*landingShot(),base,7+10*SpiritPath.smoother(sample));
        float angle=!cut.shortTrip()?CameraPath.travelPitch(sample,base):
            Mth.lerp(cut.frame(sample),base,cut==TravelCut.RETURN?9:18-12*SpiritPath.smoother((sample-20)/68));
        return lastPitch=exiting?Mth.lerp(exitBlend,exitPitch,base):
            Mth.lerp(weight(),base,Mth.lerp(ruptureShot(),angle,4+7*Rupture.fall(sample)));
    }
    public static float yaw(float yaw){
        if(old==null)return yaw;
        float base=old.isMirrored()?yaw+180:yaw;
        if(!travelling)return base;
        if(landing){
            float start=initialYaw+CameraPath.shortest(base-initialYaw);
            float side=CameraPath.shortest(focusYaw-initialYaw)>0?-1:1;
            return start+weight()*landingShot()*(initialYaw-start+side*(cut.shortTrip()?8:34+15*SpiritPath.smoother(sample)));
        }
        if(exiting)return lastYaw=exitYaw+CameraPath.shortest(base-exitYaw)*exitBlend;
        float target=CameraPath.travelYaw(sample,initialYaw,focusYaw,base);
        float delta=CameraPath.shortest(focusYaw-initialYaw);
        float side=delta>0?-1:1;
        if(cut.shortTrip()){
            float start=initialYaw+CameraPath.shortest(base-initialYaw);
            target=Mth.lerp(cut.frame(sample),start,initialYaw+side*cut.arc(sample));
        }
        float portrait=SpiritPath.smoother((sample-15)/48)*(1-SpiritPath.smoother((sample-102)/38));
        float portraitAngle=cut.shortTrip()?112:144;
        if(cut.shortTrip())target=Mth.lerp(portrait,target,initialYaw+delta+side*portraitAngle);
        float lateral=initialYaw+delta+side*(107-19*Rupture.pull(sample));
        target=Mth.lerp(ruptureShot()*(1-Rupture.ramp(sample,116,140)),target,lateral);
        return lastYaw=CameraPath.blendYaw(initialYaw,base,target,weight());
    }
    private void tick(ClientTickEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(mc.isPaused()&&mc.level!=null&&mc.getConnection()!=null)return;
        CodexCapture.tick(mc);
        Visuals.updateLight(mc);
        Ascension.tick(mc);
        float t=mc.player==null||mc.level==null?-1:castTime(mc.player.getId());
        float gain=1-.52f*Mth.clamp((t-56)/7,0,1)*(1-Mth.clamp((t-67)/10,0,1));
        if(t>114&&Ascension.fatal(mc.player.getId()))
            gain*=1-.9f*SpiritPath.smoother((t-114)/7)*(1-SpiritPath.smoother((t-119)/11));
        if(ambience!=gain){
            ambience=gain;
            var channel=net.minecraft.sounds.SoundSource.AMBIENT;
            mc.getSoundManager().updateSourceVolume(channel,mc.options.getSoundSourceVolume(channel));
        }
        if(old==null)return;
        if(travelling&&!landing&&t<0&&sample<139&&!exiting)leaveShot();
        boolean done=landing?mc.player==null||Ascension.arrivalProgress(mc.player.getId(),0)>=1:exiting?exitBlend>=1:travelling?t<0||t>=140:
            mc.player==null||!mc.player.isUsingItem()||!mc.player.getUseItem().is(Runas.CHISEL.get())||
            !mc.player.getOffhandItem().is(Runas.BOOK.get())||Ascension.writing(mc.player.getId(),0)>=160;
        if(mc.player==null||!mc.player.isAlive()||mc.level!=world||mc.screen!=null||
            --remaining< -10||done||mc.options.getCameraType()!=CameraType.THIRD_PERSON_BACK){
            restore(mc);
        }
    }
}
