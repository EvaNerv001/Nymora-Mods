package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import etherealms.races.client.screen.BardScreen;
import etherealms.races.item.BardPhrase;
import etherealms.races.item.ModItems;
import etherealms.races.network.BardRecital;
import etherealms.races.network.LutePacket;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/** One musical clock for the audio, gestures, camera and world-space ornaments. */
public final class BardRecitalFx {
    private static final Map<Integer,BardRecitalFx> active=new HashMap<>();
    private static final ResourceLocation FX=ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"textures/gui/bard/fx.png");
    private static final int GOLD=0xffc65e,BLUE=0x72bdff,GREEN=0x7cefb1;
    private static BardRecitalFx shot;
    private final AbstractClientPlayer player;
    private final BardRecital song;
    private final etherealms.races.item.BardScore score;
    private final BardPhrase phrase;
    private final long start;
    private java.util.List<Integer> recipients=java.util.List.of();
    private static final RenderType GLOW=RenderType.entityTranslucentEmissive(FX);
    private static final Vec3[] CORNERS=new Vec3[8];
    static {
        for(int i=0;i<8;i++) CORNERS[i]=new Vec3((i&1)==0?-.12:.12,(i&2)==0?-.12:.12,(i&4)==0?-.12:.12);
    }
    private final org.joml.Quaternionf glyphRotation=new org.joml.Quaternionf();
    private int next;
    private net.minecraft.client.resources.sounds.SimpleSoundInstance track;
    private float age,pulse,cameraPulse;
    private static int viewerId;
    private static long lastFrame;
    private static float blend,exitYaw,exitPitch,exitZoom,exitDrop,exitFov;
    private static long releasedAt;

    private BardRecitalFx(AbstractClientPlayer p,BardRecital packet) {
        player=p; song=packet;
        score=packet.score();
        phrase=BardPhrase.of(score,song.tier(),song.debut());

        start=packet.start();
    }
    public static void register() {
        BardRecital.receive=BardRecitalFx::begin;
        NeoForge.EVENT_BUS.addListener(BardRecitalFx::frame);
        NeoForge.EVENT_BUS.addListener(BardRecitalFx::world);

        NeoForge.EVENT_BUS.addListener(BardRecitalFx::zoom);
    }
    public static void stop(int id) {
        var old=active.remove(id);
        if(old!=null) old.finish();
    }
    private static void begin(BardRecital packet) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || !(mc.level.getEntity(packet.musician()) instanceof AbstractClientPlayer p)) return;
        if(packet.style()==-1 || packet.style()==64) {
            var current=active.get(p.getId());
            if(current!=null && current.start==packet.start()) {
                if(packet.style()==-1) stop(p.getId());
                else current.recipients=packet.allies();
            }
            return;
        }
        stop(p.getId());
        var fx=new BardRecitalFx(p,packet);
        active.put(p.getId(),fx);
        if(p==mc.player && mc.screen==null && p.hurtTime==0) {
            shot=fx;
        }
    }
    private void finish() {
        if(track!=null) Minecraft.getInstance().getSoundManager().stop(track);
        release();
    }
    private void release() {
        if(shot==this) {
            releasedAt=net.minecraft.Util.getMillis();
            shot=null;
        }
    }

    static boolean externalView() {
        return blend>0 && Minecraft.getInstance().gameRenderer.getMainCamera().isDetached();
    }

    // Follow the original camera every frame. Never change the player's perspective option.
    public static SummonCamera.Frame camera(Camera camera,Entity actor,float pt,boolean mirror) {
        var mc=Minecraft.getInstance();
        if(actor!=mc.player || actor==null) return null;
        boolean playing=mc.screen instanceof BardScreen || (shot!=null && shot.player==actor);
        if(!playing && blend==0) return null;
        long now=net.minecraft.Util.getMillis();
        if(viewerId!=actor.getId() || lastFrame==0) {
            viewerId=actor.getId();
            releasedAt=0;
            blend=0;
            lastFrame=now;
        }
        float dt=Math.clamp(now-lastFrame,0L,65L);
        lastFrame=now;
        blend=Math.clamp(blend+dt*(playing?1F/640:-1F/490),0F,1F);
        if(blend==0) {if(!playing) lastFrame=0; return null;}
        float k=blend*blend*(3-2*blend);
        float yaw=camera.getYRot()+(mirror?0:180*k);
        float pitch=Mth.lerp(k,camera.getXRot(),7F);
        Vec3 eye=actor.getEyePosition(pt);
        Vec3 original=camera.getPosition();
        float height=Mth.clamp(actor.getBbHeight(),.8F,2.8F);
        Vec3 focus=actor.getPosition(pt).add(0,height*.63,0);
        double distance=Mth.lerp(k,original.distanceTo(eye),Math.max(2.25,height*1.78));
        if(shot!=null && shot.player==actor) {
            float u=Math.clamp(shot.age/shot.phrase.end(),0F,1F);
            // Ease the orbit at both ends of the phrase.
            u=u*u*u*(u*(u*6-15)+10);
            float sweep=Mth.sin(u*Mth.PI),arc=Mth.cos(u*Mth.PI);
            float w=k*shot.envelope()*(shot.song.debut()?1F:.55F)*(shot.song.tier()==3?1.22F:1F);
            float turn,rise,push;
            switch(shot.song.skill()) {
                case 0 -> {turn=-24*arc; rise=-5*sweep; push=.28F*sweep;}
                case 1 -> {turn=20*arc; rise=10*arc-3; push=.16F*sweep;}
                case 2 -> {turn=16*sweep; rise=12*arc; push=.21F*sweep;}
                case 3 -> {turn=28*arc; rise=-8*arc; push=.2F*sweep;}
                case 4 -> {turn=-26*sweep; rise=-7*arc; push=.24F*sweep*sweep;}
                default -> {turn=14*Mth.sin(u*6.283185F); rise=8*sweep; push=.12F*(1+arc);}
            }
            if(shot.song.tier()==3) {
                turn+=9*Mth.sin(u*6.283185F);
                rise+=4*Mth.cos(u*6.283185F);
            }
            exitYaw=w*turn;
            exitPitch=w*rise;
            exitZoom=w*(push+.012F*shot.cameraPulse);
            exitDrop=.23F*w*push;
            exitFov=shot.song.debut()?shot.envelope()*(shot.song.tier()==3?.065F:.035F):0;
        }
        float carry=shot!=null?1:releaseWeight(now);
        yaw+=carry*exitYaw;
        pitch+=carry*exitPitch;
        distance*=1-carry*exitZoom;
        focus=focus.add(0,-height*carry*exitDrop,0);
        Vec3 target=original.add(Vec3.directionFromRotation(camera.getXRot(),camera.getYRot())
                .scale(original.distanceTo(eye))).lerp(focus,k);
        Vec3 desired=target.subtract(Vec3.directionFromRotation(pitch,yaw).scale(distance));
        Vec3 ray=desired.subtract(eye);
        double safe=ray.length();
        for(int i=0;i<8;i++) {
            Vec3 off=CORNERS[i];
            Vec3 from=eye.add(off);
            var hit=actor.level().clip(new ClipContext(from,desired.add(off),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,actor));
            if(hit.getType()==HitResult.Type.BLOCK) safe=Math.min(safe,Math.max(0,from.distanceTo(hit.getLocation())-.12));
        }
        Vec3 pos=eye.add(ray.normalize().scale(safe));
        return new SummonCamera.Frame(pos,yaw,pitch,safe>.62);
    }
    private static void frame(RenderFrameEvent.Pre event) {
        if(active.isEmpty()) return;
        var mc=Minecraft.getInstance();
        float pt=mc.getTimer().getGameTimeDeltaPartialTick(true);
        var it=active.values().iterator();
        while(it.hasNext()) {
            var fx=it.next();
            if(!fx.update(mc,pt)) { fx.finish(); it.remove(); }
        }
    }
    private boolean update(Minecraft mc,float pt) {
        if(mc.level!=player.level() || mc.player==null || player.isRemoved() || !player.isAlive()
                || player.isSpectator() || !player.isHolding(ModItems.ARCANE_LUTE.get())) return false;
        if(shot==this && (mc.screen!=null || player.hurtTime>0))
            release();
        age=mc.level.getGameTime()-start+pt;
        if(age>=phrase.end()) return false;
        if(age<0 || mc.isPaused()) return true;
        if(score.recording()>=0 && track==null) {
            track=BardScreen.recording(player,score.recording(),-1);
            mc.getSoundManager().play(track);
        }
        while(next<phrase.beats().length && age>=phrase.beats()[next]) {
            int note=score.note(phrase.first()+next);
            int gate=phrase.gates()[next++];
            if(track!=null) {
                LuteMotion.strike(player,note,song.skill(),song.tier(),gate);
            } else {
                BardScreen.instrument(new LutePacket(player.getId(),note,gate),song.skill(),song.tier());
            }
        }
        float since=next==0?10:age-phrase.beats()[next-1];
        pulse=1-LuteLayer.ease(0,4,since);
        cameraPulse=0;
        for(int j=next-1;j>=0 && age-phrase.beats()[j]<5;j--) {
            float t=age-phrase.beats()[j];
            cameraPulse=Math.max(cameraPulse,LuteLayer.ease(0,1.5F,t)*(1-LuteLayer.ease(1.5F,5,t)));
        }
        return true;
    }
    static void dance(AbstractClientPlayer player,LuteMotion motion,float weight) {
        var fx=active.get(player.getId());
        if(fx==null || fx.player!=player || fx.age<=0 || weight<=0) return;
        // Pulse of the recorded arrangements. The fast hymn uses half time.
        int bpm=switch(fx.song.skill()) {
            case 0 -> 134;
            case 1 -> 84;
            case 2 -> 95;
            case 3 -> 132;
            case 4 -> 120;
            default -> 140;
        };
        motion.dance(fx.age*Mth.PI*bpm/1200F,weight*fx.envelope());
    }

    private float envelope() {
        return LuteLayer.ease(0,6,age)*(1-LuteLayer.ease(phrase.end()-9,phrase.end(),age));
    }
    private static float releaseWeight(long now) {
        return releasedAt==0?0:1-LuteLayer.ease(0,300,now-releasedAt);
    }
    private static void zoom(ViewportEvent.ComputeFov e) {
        if(blend<=0 || exitFov<=0) return;
        float weight=shot!=null?1:releaseWeight(net.minecraft.Util.getMillis());
        e.setFOV(e.getFOV()*(1-weight*exitFov));
    }

    // Already in the exact OBJ frame, including racial offsets and the current body pose.
    static void soundboard(PoseStack ps,net.minecraft.client.renderer.MultiBufferSource buffers,AbstractClientPlayer p) {
        if(active.isEmpty()) return;
        var fx=active.get(p.getId());
        if(fx==null || fx.player!=p || fx.next==0 || fx.age<0 || p.isInvisible()) return;
        float opacity=(.82F+.18F*fx.envelope())*(1-LuteLayer.ease(fx.phrase.end()-6,fx.phrase.end(),fx.age));
        if(opacity<.02F) return;
        var out=buffers.getBuffer(GLOW);
        int skill=fx.song.skill();
        for(int j=fx.next-1;j>=Math.max(0,fx.next-3);j--) {
            float t=(fx.age-fx.phrase.beats()[j])/12F;
            if(t<0 || t>=1) continue;
            int note=fx.score.note(fx.phrase.first()+j);
            float x=(2.5F-Integer.numberOfTrailingZeros(note)/4)*.02F;
            int c=color(skill,j);
            int trail=p.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>324?1:4;
            for(int n=0;n<trail;n++) {
                float u=t-n*.055F;
                if(u<0) break;
                float arc=(j%2==0?1:-1)*u;
                ps.pushPose();
                ps.translate(x+arc*(.32F+.15F*Mth.sin(u*5+skill)),-.38F+.24F*u,.104F+u*.32F);
                ps.mulPose(fx.glyphRotation.rotationZ(-1.18F+.28F*arc));
                float light=opacity*(1-LuteLayer.ease(.28F,1,u))*(1-.2F*n);
                if(n==0) billboard(ps.last(),out,2,.125F,c,light*.52F);
                billboard(ps.last(),out,1,n==0?.051F:.023F,c,light);
                ps.popPose();
            }
        }
    }

    private static void world(RenderLevelStageEvent e) {
        if(active.isEmpty() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null) return;
        Camera camera=e.getCamera();
        float pt=e.getPartialTick().getGameTimeDeltaPartialTick(true);
        var buffers=mc.renderBuffers().bufferSource();
        // Solid terrain is already in depth. In water, write the glyph core before the color-only pass.
        RenderType type=GLOW;
        int budget=48;
        for(var fx:active.values()) {
            if(fx.age<0 || fx.player.distanceToSqr(camera.getPosition())>1024 || fx.player.level()!=mc.level || fx.player.isInvisible()) continue;
            fx.drawActor(e.getPoseStack(),buffers,camera,fx.player,pt,false);
            if(fx.recipients.isEmpty()) continue;
            for(int id:fx.recipients) {
                if(budget<=0) break;
                if(mc.level.getEntity(id) instanceof AbstractClientPlayer ally && ally.isAlive() && !ally.isInvisible()
                        && ally.distanceToSqr(fx.player)<1024) {
                    fx.drawActor(e.getPoseStack(),buffers,camera,ally,pt,true);
                    budget--;
                }
            }
        }
        buffers.endBatch(type);
    }
    private static final RenderType WATER_CORE=RenderType.entityTranslucent(FX);
    private void drawActor(PoseStack ps,net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,
                           Camera camera,AbstractClientPlayer actor,float pt,boolean ally) {
        if(actor.isInWater() || actor.isUnderWater() || camera.getFluidInCamera()==net.minecraft.world.level.material.FogType.WATER) {
            draw(ps,buffers.getBuffer(WATER_CORE),camera,actor,pt,ally,true);
            buffers.endBatch(WATER_CORE);
        }
        draw(ps,buffers.getBuffer(GLOW),camera,actor,pt,ally,false);
    }
    private static int color(int skill,int n) {
        boolean first=(n&1)==0;
        return switch(skill) {
            case 0 -> first?GOLD:0xff9335;
            case 1 -> first?BLUE:0x488aff;
            case 2 -> first?GREEN:0x35e579;
            case 3 -> first?GOLD:GREEN;
            case 4 -> first?GOLD:BLUE;
            default -> first?BLUE:GREEN;
        };
    }

    private void draw(PoseStack ps,VertexConsumer out,Camera camera,AbstractClientPlayer actor,float pt,boolean ally,boolean core) {
        double distance=actor.distanceToSqr(camera.getPosition());
        if(distance>1024) return;
        float last=phrase.beats()[phrase.beats().length-1];
        float strength=envelope()*LuteLayer.ease(1,Math.min(12,last*.5F),age);
        if(strength<.025F || (core && strength<.16F)) return;
        if(core) strength*=.84F;
        boolean far=distance>324;
        int skill=song.skill();
        float h=Mth.clamp(actor.getBbHeight(),.7F,2.8F);
        float r=Math.max(.55F,actor.getBbWidth()*.95F);
        Vec3 at=actor.getPosition(pt).subtract(camera.getPosition());
        double lift=0;
        if(actor.isInWater() && !actor.isUnderWater()) {
            var pos=actor.blockPosition();
            var fluid=actor.level().getFluidState(pos);
            lift=Math.clamp(pos.getY()+fluid.getHeight(actor.level(),pos)-actor.getY()-.09*h,0,.7);
        }
        ps.pushPose();
        ps.translate(at.x,at.y+lift,at.z);
        h=Math.max(.6F,h-(float)lift);
        if(!ally && next>0) {
            // Two trails wind below the shoulders, leaving the face and fretboard clear.
            float turn=age*.095F*(skill==5?-1:1);
            for(int side=0;side<2;side++) {
                float angle=turn+side*Mth.PI;
                float reach=r*(1.48F+.1F*Mth.sin(age*.17F+side));
                int hue=color(skill,side);
                if(!core) ribbon(ps.last(),out,angle,reach,h,side,hue,strength,far,skill==5?-1:1);
                float x=reach*Mth.cos(angle),z=reach*Mth.sin(angle);
                float y=trailHeight(angle,h,side,1);
                if(!core) sprite(ps,out,camera,x,y,z,2,.16F+.06F*pulse,hue,.66F*strength);
                sprite(ps,out,camera,x,y,z,1,.063F+.025F*pulse,0xfff6de,strength);
            }
            // A pluck sheds one small note. Its path is independent of later attacks.
            for(int j=next-1;j>=0;j--) {
                float u=(age-phrase.beats()[j])/21F;
                if(u>=1) break;
                if(u<0 || (far && j!=next-1)) continue;
                float angle=j*2.4F+u*1.15F;
                float radius=r*(.88F+.94F*u);
                float x=radius*Mth.cos(angle),z=radius*Mth.sin(angle);
                float y=h*(.44F+.32F*u+.06F*Mth.sin(u*Mth.PI));
                float a=strength*LuteLayer.ease(0,.16F,u)*(1-LuteLayer.ease(.5F,1,u));
                int hue=color(skill,j);
                if(!core) sprite(ps,out,camera,x,y,z,2,.14F,hue,.5F*a);
                sprite(ps,out,camera,x,y,z,(j&1)==0?0:5,.074F,hue,a);
            }
        }
        if(age>=last) {
            // Only server-confirmed recipients share the final expanding constellation.
            float u=LuteLayer.ease(0,phrase.end()-last,age-last);
            int count=far?4:12;
            for(int i=0;i<count;i++) {
                float t=i*2*Mth.PI/count+u*.65F;
                float radius=r*(.9F+.96F*u);
                float y=h*(.14F+.48F*u+.09F*Mth.sin(t*3+u*Mth.PI));
                float x=radius*Mth.cos(t),z=radius*Mth.sin(t);
                int hue=color(skill,i);
                if(!core) sprite(ps,out,camera,x,y,z,2,.13F,hue,.6F*strength);
                sprite(ps,out,camera,x,y,z,i%3==0?4:1,.07F,hue,strength);
            }
        }
        ps.popPose();
    }

    private static float trailHeight(float angle,float h,int side,float progress) {
        return h*(.16F+.32F*progress+.06F*side+.085F*Mth.sin(2*angle+side));
    }

    // Sample the vertical light falloff in the fourth atlas cell along a continuous strip.
    private static void ribbon(PoseStack.Pose pose,VertexConsumer out,float angle,float radius,
                               float h,int side,int hue,float strength,boolean far,int direction) {
        int segments=far?12:32;
        float x=0,y=0,z=0,alpha=0;
        float halfWidth=.037F*h;
        for(int i=0;i<=segments;i++) {
            float u=i/(float)segments;
            float theta=angle+direction*(u-1)*3.65F;
            float nx=radius*Mth.cos(theta),nz=radius*Mth.sin(theta);
            float ny=trailHeight(theta,h,side,u);
            float a=strength*u*.83F;
            if(i>0) {
                vertex(pose,out,x,y-halfWidth,z,.75F,.665F,hue,alpha);
                vertex(pose,out,nx,ny-halfWidth,nz,.75F,.665F,hue,a);
                vertex(pose,out,nx,ny+halfWidth,nz,.75F,.335F,hue,a);
                vertex(pose,out,x,y+halfWidth,z,.75F,.335F,hue,alpha);
            }
            x=nx; y=ny; z=nz; alpha=a;
        }
    }

    private static void sprite(PoseStack ps,VertexConsumer out,Camera camera,float x,float y,float z,
                               int glyph,float size,int color,float opacity) {
        if(opacity<.04F) return;
        ps.pushPose();
        ps.translate(x,y,z);
        ps.mulPose(camera.rotation());
        billboard(ps.last(),out,glyph,size,color,opacity);
        ps.popPose();
    }
    private static void billboard(PoseStack.Pose p,VertexConsumer v,int glyph,float s,int c,float a) {
        a=Math.clamp(a,0F,1F);
        if(glyph==0 || glyph==5) a=1-(1-a)*(1-a);
        float u=(glyph%2)*.5F+.002F,w=(glyph/2)/3F+.001F;
        float right=u+.496F;
        vertex(p,v,-s,-s,0,u,w+1F/3-.002F,c,a);vertex(p,v,s,-s,0,right,w+1F/3-.002F,c,a);
        vertex(p,v,s,s,0,right,w,c,a);vertex(p,v,-s,s,0,u,w,c,a);
    }
    private static void vertex(PoseStack.Pose p,VertexConsumer v,float x,float y,float z,float u,float w,int color,float a) {
        v.addVertex(p,x,y,z).setColor(color|(Math.clamp((int)(a*255),0,255)<<24))
                .setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(p,0,1,0);
    }
}
