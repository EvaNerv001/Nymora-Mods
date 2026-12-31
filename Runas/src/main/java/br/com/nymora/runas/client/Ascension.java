package br.com.nymora.runas.client;

import br.com.nymora.runas.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;

/** Short-lived visual events only. Arrival waits for the destination world's chunk. */
final class Ascension {
    @FunctionalInterface
    interface Pulse {
        Runnable play(Minecraft client,net.minecraft.world.phys.Vec3 center,int stage,int ticks);
    }
    static Pulse pulse=(client,center,stage,ticks)->null;
    private static final ResourceLocation AURA=texture("aura"),WAVE=texture("wave"),SEAL=texture("lit_core");
    private static final MultiBufferSource.BufferSource BUFFER=MultiBufferSource.immediate(new ByteBufferBuilder(131072));
    private static final Map<Integer,Effect> effects=new LinkedHashMap<>();
    private static ResourceLocation texture(String id){return Runas.id("textures/ritual/"+id+".png");}
    private static final class Effect {
        final RuneNet.Fx fx;
        final BlockPos block;
        int age=-1,wait,fade=-1,nextPulse;
        float heard=-1,stoppedCharge;
        private net.minecraft.client.resources.sounds.SimpleSoundInstance[] voices;
        private int voice;
        void sound(Minecraft mc){
            RitualScore score;
            float now;
            if(skipRequested)return;
            if(fx.phase()==RuneNet.CHARGE){
                if(fade>=0||mc.player==null||mc.player.distanceToSqr(fx.x(),fx.y(),fx.z())>32*32)return;
                float tick=time(0);
                if(heard<67&&tick>=67)play(mc,new RitualScore.Beat(0,Chime.INK_END,.41f,.92f));
                else if(heard<17&&tick>=17)play(mc,new RitualScore.Beat(0,Chime.ACTIVATE,.31f,.94f));
                heard=tick;
                return;
            }
            if(fx.phase()==RuneNet.CAST&&age<fx.cut().wakeTicks())return;
            if(fx.phase()==RuneNet.WRITE){
                now=time(0)/90;
                score=RitualScore.WRITE;
            }else if(fx.phase()==RuneNet.ARRIVE){
                now=(float)age/fx.duration();
                score=fx.duration()<=10?RitualScore.QUICK_RETURN:
                    fx.kind()==RuneNet.DISTORTED_ARRIVAL?RitualScore.DISTORTION:
                    fx.cut().shortTrip()?RitualScore.QUICK_RETURN:RitualScore.ARRIVAL;
            }else if(fx.phase()==RuneNet.CAST){
                now=time(0);
                score=state==TravelState.UNSTABLE_FAILURE&&now>=114?RitualScore.FATAL:
                    fx.cut()==TravelCut.RETURN?RitualScore.DIRECT:
                    fx.cut().shortTrip()?RitualScore.BRIEF:RitualScore.DEPART;
            }else return;
            if(now<=heard)return;
            var cue=score.crossed(heard,now,state==TravelState.STABLE);
            heard=now;
            if(cue==null||mc.player==null||mc.player.distanceToSqr(fx.x(),fx.y(),fx.z())>32*32)return;
            play(mc,cue);
        }
        void play(Minecraft mc,RitualScore.Beat cue){
            var channel=fx.phase()==RuneNet.WRITE?net.minecraft.sounds.SoundSource.BLOCKS:net.minecraft.sounds.SoundSource.PLAYERS;
            float pitch=cue.pitch()*(.974f+.052f*mc.level.random.nextFloat());
            if(cue.sound()==Chime.ABSORB||cue.sound()==Chime.SEARCH||cue.sound()==Chime.ABSORB_SHORT||cue.sound()==Chime.SEARCH_SHORT){
                float duration=reply?remaining*40/(140-from):fx.cut().motionTicks(fx.duration())*40f/140;
                pitch=Mth.clamp((fx.cut().shortTrip()?23.6f:110.8f)/Math.max(1,duration),.55f,1.92f);
            }
            var sound=new net.minecraft.client.resources.sounds.SimpleSoundInstance(cue.sound().sound(),channel,
                cue.volume(),pitch,net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom(),fx.x(),fx.y(),fx.z());
            if(voices==null)voices=new net.minecraft.client.resources.sounds.SimpleSoundInstance[3];
            var manager=mc.getSoundManager();
            if(voices[voice]!=null&&manager.isActive(voices[voice]))manager.stop(voices[voice]);
            voices[voice]=sound;
            voice=(voice+1)%voices.length;
            manager.play(sound);
        }
        void silence(){
            if(voices==null)return;
            var manager=Minecraft.getInstance().getSoundManager();
            for(var sound:voices)if(sound!=null)manager.stop(sound);
            voices=null;
        }
        private Runnable[] emitters;
        void stop(){
            if(emitters==null)return;
            for(var stop:emitters)if(stop!=null)stop.run();
            emitters=null;
        }
        private void track(int stage,Runnable stop){
            if(stop==null)return;
            if(emitters==null)emitters=new Runnable[4];
            emitters[stage]=stop;
        }
        void photon(Minecraft mc){
            if(mc.player==null||mc.player.distanceToSqr(fx.x(),fx.y(),fx.z())>24*24)return;
            if(fx.phase()!=RuneNet.ARRIVE&&fx.phase()!=RuneNet.CAST)return;
            if(fx.player()!=mc.player.getId()&&remotePulses++>=3)return;
            if(fx.phase()==RuneNet.ARRIVE){
                if(age==0)track(3,pulse.play(mc,new net.minecraft.world.phys.Vec3(fx.x(),fx.y(),fx.z()),3,fx.duration()));
                return;
            }
            if(fx.phase()!=RuneNet.CAST||nextPulse>=3)return;
            float t=time(0);
            if(t<(nextPulse==0?16:nextPulse==1?70:97))return;
            int stage=nextPulse++;
            if(fx.cut().shortTrip()&&stage==1)return;
            if(state!=TravelState.STABLE&&stage>=1)return;
            var actor=mc.level.getEntity(fx.player());
            if(actor==null||!actor.isAlive())return;
            track(stage,pulse.play(mc,stage==2?actor.position():new net.minecraft.world.phys.Vec3(fx.x(),fx.y(),fx.z()),stage,Math.max(1,(int)((140-t)*fx.cut().motionTicks(fx.duration())/140))));
        }
        TravelState state;
        final SpiralInk ink;
        final InkScore script;
        final long start;
        float resumed,from,remaining,slope;
        boolean reply,skipRequested;
        double bearing=Double.NaN;
        float clearance,previousClearance;
        void headroom(Minecraft mc){
            if(fx.phase()!=RuneNet.CAST&&fx.phase()!=RuneNet.ARRIVE)return;
            previousClearance=clearance;
            var actor=mc.level.getEntity(fx.player());
            if(actor==null)return;
            boolean open=actor.level().noCollision(actor,actor.getBoundingBox().move(0,.52,0));
            clearance=Mth.clamp(clearance+(open?.25f:-.25f),0,1);
        }
        float elevation(float partial,float phase){
            float lift=fx.cut().lift(phase);
            if(state!=TravelState.STABLE){
                float drift=ease((phase-28)/24)*(1-ease((phase-68)/17));
                float loss=state==TravelState.UNSTABLE_FAILURE?ease((phase-114)/12):0;
                lift*=1+.048f*drift*Mth.sin(phase*.32f)+.15f*loss*Mth.sin(phase*.4f);
                lift=Math.min(.515f,lift);
                if(state==TravelState.UNSTABLE_FAILURE)
                    lift*=(1-.27f*loss*(.5f+.5f*Mth.sin(phase*.46f)))*(1-Rupture.fall(phase));
            }
            return lift*ease(Mth.lerp(partial,previousClearance,clearance));
        }
        final net.minecraft.world.phys.AABB bounds;
        Effect(RuneNet.Fx fx){
            this.fx=fx;
            // Both unanchored paths share the opening until the validated reply.
            state=fx.kind()==RuneNet.UNBOUND_CAST?TravelState.UNSTABLE_SUCCESS:TravelState.STABLE;
            ink=fx.phase()==RuneNet.CAST?new SpiralInk():null;
            script=fx.phase()==RuneNet.WRITE?new InkScore():null;
            block=BlockPos.containing(fx.x(),fx.y(),fx.z());
            start=fx.start();
            // Include travellers standing at the rim and their departing fragments.
            double r=fx.phase()==RuneNet.CAST?7.5:5;
            bounds=new net.minecraft.world.phys.AABB(fx.x()-r,fx.y()-1,fx.z()-r,fx.x()+r,fx.y()+6,fx.z()+r);
        }
        float time(float partial){
            if(fx.phase()==RuneNet.CAST){
                float frame=Math.max(0,age+partial);
                if(!reply)return fx.cut().motion(frame,fx.duration());
                float u=Mth.clamp((frame-resumed)/remaining,0,1);
                return SpiritPath.resume(u,from,slope);
            }
            var l=Minecraft.getInstance().level;
            float ticks=Math.max(0,l.getGameTime()-start+partial);
            if(fx.phase()==RuneNet.WRITE)return Math.min(90,90*ticks/fx.duration());
            if(fx.phase()==RuneNet.CHARGE)return fade<0?ticks+1:stoppedCharge;
            return SpiritPath.phase(ticks,fx.duration(),reply);
        }
    }
    static TravelCut cut(int id){
        var e=effects.get(id);
        return e==null?TravelCut.FIRST:e.fx.cut();
    }
    static boolean anchored(int id){
        var e=effects.get(id);
        return e!=null&&e.fx.phase()==RuneNet.CAST&&e.state==TravelState.STABLE;
    }
    static boolean fatal(int id){
        var e=effects.get(id);
        return e!=null&&e.state==TravelState.UNSTABLE_FAILURE;
    }
    static float corruption(BlockPos pos,float partial){
        for(var e:effects.values())if(e.state==TravelState.UNSTABLE_FAILURE&&e.block.equals(pos))
            return ease((e.time(partial)-114)/10);
        return 0;
    }
    static boolean waking(int id){
        var e=effects.get(id);
        return e!=null&&!e.skipRequested&&e.fx.phase()==RuneNet.CAST&&e.age<e.fx.cut().wakeTicks();
    }
    static float wake(BlockPos pos,float partial){
        for(var e:effects.values())if(e.fx.phase()==RuneNet.CAST&&e.block.equals(pos)&&e.age>=0)
            return e.fx.cut().wake(e.age+partial);
        return -1;
    }
    static boolean anchoredAt(BlockPos pos){
        for(var e:effects.values())if(e.fx.phase()==RuneNet.CAST&&e.block.equals(pos)&&e.age>=0)
            return e.state==TravelState.STABLE;
        return false;
    }
    static float at(BlockPos pos,float partial){
        for(var e:effects.values())if(e.fx.phase()==RuneNet.CAST&&e.block.equals(pos)&&e.age>=0)return e.time(partial);
        return -1;
    }
    static final class Charge {float tick,fade;}
    static void charge(BlockPos pos,float partial,Charge result){
        float best=0,tick=0,fade=0;
        for(var e:effects.values())if(e.fx.phase()==RuneNet.CHARGE&&e.block.equals(pos)&&e.age>=0){
            float f=e.fade<0?1:ease((e.fade-partial)/10);
            float u=e.time(partial);
            float score=f*Math.min(RitualRules.CHARGE,u);
            if(score>best){best=score;tick=u;fade=f;}
        }
        result.tick=tick;result.fade=fade;
    }
    static float writing(int id,float partial){
        var e=effects.get(id);
        return e==null||e.fx.phase()!=RuneNet.WRITE?160:e.time(partial)*160/90;
    }
    static boolean distorted(int id){
        var e=effects.get(id);
        return e!=null&&e.fx.kind()==RuneNet.DISTORTED_ARRIVAL;
    }
    static float arrivalProgress(int id,float partial){
        var e=effects.get(id);
        return e==null||e.fx.phase()!=RuneNet.ARRIVE?1:(e.age+partial)/Math.max(1,e.fx.duration());
    }
    static float material(int id,float partial){
        var e=effects.get(id);
        if(e==null)return 1;
        if(e.state==TravelState.UNSTABLE_FAILURE)return 1-ease((e.time(partial)-115)/24);
        if(e.age<0){
            var level=Minecraft.getInstance().level;
            if(e.fx.phase()!=RuneNet.ARRIVE||level==null||!level.dimension().location().toString().equals(e.fx.dimension()))return 1;
            var actor=level.getEntity(id);
            return actor!=null&&actor.distanceToSqr(e.fx.x(),e.fx.y(),e.fx.z())<=9?0:1;
        }
        float phase;
        if(e.fx.phase()==RuneNet.ARRIVE){
            float u=(e.age+partial)/e.fx.duration();
            return Mth.clamp(distorted(id)?(u-.085f)/.345f:(u-.14f)/.65f,0,1);
        }
        else if(e.fx.phase()==RuneNet.CAST&&e.reply)phase=e.state==TravelState.STABLE?(e.time(partial)-108)/32:(e.time(partial)-114)/26;
        else return 1;
        return 1-ease((phase-.06f)/.86f);
    }
    static float elevation(int id,float partial){
        var e=effects.get(id);
        if(e!=null&&e.fx.phase()==RuneNet.ARRIVE&&e.age>=0&&!distorted(id)){
            float u=arrivalProgress(id,partial);
            return .125f*ease(Mth.lerp(partial,e.previousClearance,e.clearance))*ease(u/.28f)*(1-ease((u-.70f)/.19f));
        }
        return e==null||e.fx.phase()!=RuneNet.CAST?0:e.elevation(partial,e.time(partial));
    }
    static float actorTime(int id,float partial){
        var e=effects.get(id);
        return e==null||e.fx.phase()!=RuneNet.CAST?-1:e.time(partial);
    }
    static void requestSkip(int id){
        var e=effects.get(id);
        if(e!=null&&e.fx.phase()==RuneNet.CAST&&!e.skipRequested){
            e.skipRequested=true;
            e.silence();
            RunasClient.leaveShot();
            Passage.cancel();
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new RuneNet.Action(e.block,5,e.fx.slot(),""));
        }
    }
    static void receive(RuneNet.Fx fx){
        var mc=Minecraft.getInstance();
        int key=fx.phase()==RuneNet.ECHO?~fx.player():fx.player();
        var previous=effects.get(key);
        if(previous!=null){
            if(previous.fx.equals(fx))return;
            if((fx.phase()==RuneNet.STOP||fx.phase()==RuneNet.REPLY)
                    &&!previous.fx.dimension().equals(fx.dimension()))return;
        }
        if(mc.player!=null&&mc.player.getId()==fx.player()){
            if(fx.phase()==RuneNet.STOP)Passage.cancel();
            if(fx.phase()==RuneNet.CAST)Passage.reset();
            if(fx.phase()==RuneNet.ARRIVE)Passage.arrive();
        }
        if(fx.phase()==RuneNet.REPLY){
            var e=effects.get(key);
            if(e!=null&&e.fx.phase()==RuneNet.CAST&&e.fx.dimension().equals(fx.dimension())){
                if(e.reply||fx.start()<e.start)return;
                float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
                e.resumed=Math.max(0,e.age+partial);
                e.from=e.time(partial);
                e.remaining=Math.max(1,fx.duration()+(fx.start()-e.start)-e.resumed);
                e.slope=SpiritPath.tangent(Math.max(0,e.resumed-e.fx.cut().wakeTicks()),e.fx.cut().motionTicks(e.fx.duration()),e.remaining,e.from);
                if(e.fx.kind()==RuneNet.UNBOUND_CAST&&fx.kind()==RuneNet.FATAL_REPLY)
                    e.state=TravelState.UNSTABLE_FAILURE;
                e.reply=true;
                if(mc.player!=null&&fx.player()==mc.player.getId())RunasClient.extendShot(e.remaining);
            }
            return;
        }
        if(fx.phase()==RuneNet.STOP&&previous!=null&&previous.fx.phase()==RuneNet.CHARGE){
            if(previous.fade<0){
                previous.stoppedCharge=previous.time(mc.getTimer().getGameTimeDeltaPartialTick(false));
                previous.silence();previous.fade=10;
            }
            return;
        }
        if(previous!=null){
            if(fx.phase()==RuneNet.STOP&&(previous.state!=TravelState.UNSTABLE_FAILURE||previous.heard<131))
                previous.silence();
            previous.stop();
        }
        effects.remove(key);
        if(fx.phase()==RuneNet.STOP)return;
        var oldest=EffectBudget.reserve(effects,mc.player==null?Integer.MAX_VALUE:mc.player.getId());
        if(oldest!=null){
            oldest.silence();
            oldest.stop();
        }
        effects.put(key,new Effect(fx));
        if(mc.player!=null&&fx.player()==mc.player.getId()&&fx.phase()==RuneNet.WRITE)
            RunasClient.begin(BlockPos.containing(fx.x(),fx.y(),fx.z()),fx.duration(),fx.phase()==RuneNet.CAST);
    }
    static void clear(){effects.values().forEach(e->{e.silence();e.stop();});effects.clear();}
    static void tick(Minecraft mc){
        if(mc.getConnection()==null){clear();return;}
        if(mc.isPaused())return;
        if(effects.isEmpty())return;
        String dimension=mc.level==null?"":mc.level.dimension().location().toString();
        remotePulses=0;
        effects.values().removeIf(e->{
            boolean remove=expired(mc,dimension,e);
            if(remove){
                if(mc.level==null||!dimension.equals(e.fx.dimension())||
                    e.fx.phase()==RuneNet.WRITE&&e.heard<.98f)e.silence();
                e.stop();
            }
            return remove;
        });
    }
    private static int remotePulses;
    private static boolean expired(Minecraft mc,String dimension,Effect e){
        if(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen&&e.fx.phase()==RuneNet.ARRIVE)return false;
        if(mc.level==null||!dimension.equals(e.fx.dimension())
            ||!mc.level.hasChunkAt(e.block))return e.age>=0||++e.wait>200;
        if(e.fx.phase()==RuneNet.ARRIVE){
            var actor=mc.level.getEntity(e.fx.player());
            if(actor==null)return e.age>=0||++e.wait>200;
            if(!actor.isAlive())return true;
            if(e.age<0&&actor.distanceToSqr(e.fx.x(),e.fx.y(),e.fx.z())>9)return ++e.wait>200;
        }
        e.age++;
        if(e.fx.phase()==RuneNet.CAST&&!e.skipRequested&&e.age==e.fx.cut().wakeTicks()&&mc.player!=null
                &&mc.player.getId()==e.fx.player()&&mc.screen==null)
            RunasClient.begin(e.block,e.fx.duration(),true);
        e.headroom(mc);
        e.photon(mc);
        e.sound(mc);
        if(e.fx.phase()==RuneNet.ARRIVE&&e.age==0&&mc.player!=null&&e.fx.player()==mc.player.getId())
        {
            Passage.ready(e.fx.duration());
            RunasClient.land(e.block,e.fx.duration());
        }
        if(e.fx.phase()==RuneNet.CHARGE){
            if(e.fade>=0)return --e.fade<=0;
            var actor=mc.level.getEntity(e.fx.player());
            return actor==null||!actor.isAlive()||actor.distanceToSqr(e.fx.x(),e.fx.y(),e.fx.z())>25||
                !(mc.level.getBlockEntity(e.block) instanceof CircleEntity);
        }
        if(e.fx.phase()==RuneNet.WRITE){
            var actor=mc.level.getEntity(e.fx.player());
            if(actor==null||!actor.isAlive())return true;
            if(actor==mc.player&&(!mc.player.isUsingItem()||!mc.player.getUseItem().is(Runas.CHISEL.get())
                ||!mc.player.getOffhandItem().is(Runas.BOOK.get())))return true;
            return e.time(0)>=90||e.age>=e.fx.duration()+4;
        }
        if(e.fx.phase()==RuneNet.CAST)return e.time(0)>=140||e.age>SpiritPath.deadline((int)Math.ceil(Math.max(e.fx.duration(),e.resumed+e.remaining)));
        return e.age>=e.fx.duration();
    }
    private static float ease(float f){return (float)SpiritPath.ease(f);}
    static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var camera=event.getCamera().getPosition();var level=Minecraft.getInstance().level;
        if(level==null)return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var ps=event.getPoseStack();
        preview(ps,camera,level);
        AnchorMarks.render(ps,camera,level,BUFFER);
        if(effects.isEmpty()){BUFFER.endBatch();return;}
        int range=Visuals.range(),quality=Visuals.density(),nearby=0;
        String dimension=level.dimension().location().toString();
        for(var e:effects.values()){
            var fx=e.fx;
            if(fx.phase()==RuneNet.CHARGE)continue;
            if(e.age<0||!fx.dimension().equals(dimension))continue;
            double distance=camera.distanceToSqr(fx.x(),fx.y(),fx.z());
            if(distance>range*range||!event.getFrustum().isVisible(e.bounds))continue;
            boolean local=level.getEntity(fx.player())==Minecraft.getInstance().player;
            int density=EffectBudget.secondaryDensity(quality,distance,local?0:++nearby);
            ps.pushPose();
            try{
                ps.translate(fx.x()-camera.x,fx.y()+.041-camera.y,fx.z()-camera.z);
                float t=e.time(partial),u=Mth.clamp((e.age+partial)/fx.duration(),0,1);
                if(fx.phase()==RuneNet.ARRIVE){
                    arrival(ps,u,density,fx.cut());
                    if(fx.kind()==RuneNet.DISTORTED_ARRIVAL){
                        float tension=DistortionPreset.suspension(u);
                        for(int i=0;i<6&&tension>0;i++){
                            float angle=i*2.4f+u*5;
                            spark(ps,.53f*Mth.sin(angle),.34f+i*.26f,.53f*Mth.cos(angle),.07f,tension*.61f);
                        }
                    }
                }
                else if(fx.phase()==RuneNet.ECHO){
                    CircleRenderer.horizontal(ps,BUFFER,SEAL,1.95f,Mth.sin(u*Mth.PI));
                    spark(ps,0,.15f+2*u,0,.38f,1-u);
                }else{
                    var actor=level.getEntity(fx.player());
                    double x=actor==null?1:Mth.lerp(partial,actor.xOld,actor.getX())-fx.x();
                    double z=actor==null?1:Mth.lerp(partial,actor.zOld,actor.getZ())-fx.z();
                    if(fx.phase()==RuneNet.WRITE){
                        if(Double.isNaN(e.bearing))e.bearing=Math.atan2(z,x);
                        ps.translate(0,-.024,0);
                        float idle=.85f+.026f*(float)Math.sin((level.getGameTime()+(double)partial)*.06);
                        int light=LevelRenderer.getLightColor(level,e.block);
                        e.script.draw(ps,BUFFER,t/90,e.bearing,light,idle);
                    }
                    else if(actor!=null){
                            float yaw=actor instanceof net.minecraft.world.entity.LivingEntity living
                                ?Mth.rotLerp(partial,living.yBodyRotO,living.yBodyRot):actor.getYRot();
                            float y=(float)(Mth.lerp(partial,actor.yOld,actor.getY())-fx.y());
                            if(actor instanceof net.minecraft.client.player.AbstractClientPlayer player&&!player.isInvisible())
                                e.ink.draw(ps,BUFFER,t,partial,(float)x,y+e.elevation(partial,t),(float)z,
                                    yaw,actor.getBbHeight(),event.getCamera(),e.state,player);
                    }
                }
            }finally{ps.popPose();}
        }
        BUFFER.endBatch();
    }
    private static BlockPos lastAim;
    private static long checked;
    private static boolean valid;
    private static void preview(PoseStack ps,net.minecraft.world.phys.Vec3 camera,net.minecraft.client.multiplayer.ClientLevel level){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||p.isUsingItem()||!p.getMainHandItem().is(Runas.CHISEL.get())||
            !p.getOffhandItem().is(Runas.BOOK.get())||!(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
            ||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||hit.getDirection()!=net.minecraft.core.Direction.UP)return;
        BlockPos pos=hit.getBlockPos().above();
        if(!pos.equals(lastAim)||level.getGameTime()!=checked){
            lastAim=pos;checked=level.getGameTime();valid=Writing.floor(level,pos);
        }
        if(!valid)return;
        ps.pushPose();
        ps.translate(pos.getX()+.5-camera.x,pos.getY()+.025-camera.y,pos.getZ()+.5-camera.z);
        for(int i=0;i<4;i++){
            ps.pushPose();ps.translate(0,0,-3.11);
            CircleRenderer.horizontal(ps,BUFFER,CircleRenderer.RUNES[1],.13f,.75f);
            ps.popPose();ps.mulPose(Axis.YP.rotationDegrees(90));
        }
        ps.popPose();
    }
    private static void face(PoseStack ps,ResourceLocation tex,double x,double y,double z,float r,float alpha,float spin){
        if(alpha<=0)return;
        ps.pushPose();ps.translate(x,y,z);
        ps.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        ps.mulPose(Axis.ZP.rotation(spin));ps.mulPose(Axis.XP.rotationDegrees(90));
        CircleRenderer.horizontal(ps,BUFFER,tex,r,alpha);ps.popPose();
    }
    private static void spark(PoseStack ps,double x,double y,double z,float size,float alpha){
        face(ps,AURA,x,y,z,size,alpha*Visuals.glow(),0);
        face(ps,AURA,x,y,z,size*.38f,alpha,0);
    }
    private static void arrival(PoseStack ps,float u,int density,TravelCut cut){
        boolean direct=cut==TravelCut.RETURN;
        if(cut.shortTrip())density=Math.max(4,density/(direct?3:2));
        float fade=1-ease((u-.68f)/.32f);
        float wave=cut.shortTrip()?ease((u-.21f)/.79f):ease((u-.53f)/.47f);
        ps.translate(0,.004,0);
        CircleRenderer.horizontal(ps,BUFFER,SEAL,direct?1.05f:1.42f,.51f*fade*Visuals.glow());
        ps.translate(0,.004,0);
        CircleRenderer.horizontal(ps,BUFFER,WAVE,.35f+(direct?.84f:1.57f)*wave,.49f*Mth.sin(wave*Mth.PI));
        // Follow the assembly front with sparse motes, leaving the silhouette visible.
        for(int i=0;i<density;i++){
            float seed=(i*.618034f)%1;
            float f=cut.shortTrip()?ease((u-.18f*seed)/.76f):ease((u-.54f*seed)/.42f);
            if(f<=0||f>=1)continue;
            float alpha=Mth.sin(f*Mth.PI);
            float angle=i*2.4f+f*1.12f;
            float r=.29f+(1-f)*(.49f+seed*.47f);
            float y=.12f+1.63f*seed+(1-f)*.42f;
            spark(ps,r*Mth.cos(angle),y,r*Mth.sin(angle),.045f+.027f*seed,alpha*alpha*.72f);
        }
    }
}
