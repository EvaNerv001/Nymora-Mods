package br.com.nymora.events.tavernclient;

import br.com.nymora.events.DrinkMotion;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Vector3f;

/**
 * Defeat collapse. The loser sways on the chair, lurches, tips off it and lands drunk on the
 * floor beside it. Every client draws the body tipping over (the server only sends the cue); the
 * loser's own client also films it: first person while swaying, a low wide shot for the fall, then
 * a slow crane rising over the body, with letterbox bars and a fade.
 */
public final class TavernCollapse {
    /** Shot changes, in ticks from the start of the collapse. */
    public static final int WIDE=38,CRANE=98;
    private static final float PIVOT=.6f,SHIFT=1.05f;
    private static final Set<Integer> pushed=new HashSet<>();
    private static final Map<Integer,float[]> floors=new HashMap<>();
    public record Shot(Vec3 pos,float yaw,float pitch,float roll,float fov){}

    private static DrinkMotion.Pose collapse(Entity e,float partial){
        if(!(e instanceof Player p))return null;
        var pose=TavernDrinkState.pose(p,partial);
        return pose!=null&&"collapse".equals(pose.animation())?pose:null;
    }
    /** Floor height under the seat, relative to the rider's position (cached per tick). */
    private static float floor(Player p){
        float[] c=floors.get(p.getId());
        if(c!=null&&c[0]==p.tickCount)return c[1];
        Vec3 from=p.position().add(0,1.2,0);
        var hit=p.level().clip(new ClipContext(from,from.add(0,-4,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        float off=hit.getType()==HitResult.Type.MISS?-.15f:(float)(hit.getLocation().y-p.getY());
        if(floors.size()>32)floors.clear();
        floors.put(p.getId(),new float[]{p.tickCount,off});
        return off;
    }
    private static float yaw(Player p,float partial){return Mth.rotLerp(partial,p.yBodyRotO,p.yBodyRot);}
    private static float smooth(float x){x=Mth.clamp(x,0,1);return x*x*(3-2*x);}

    // ------------------------------------------------------------------ body

    public static void pre(RenderLivingEvent.Pre<?,?> event){
        var pose=collapse(event.getEntity(),event.getPartialTick());
        if(pose==null)return;
        Player p=(Player)event.getEntity();
        float t=pose.time(),fall=DrinkMotion.collapseFall(t);
        float frame=180-yaw(p,event.getPartialTick());
        var ps=event.getPoseStack();
        ps.pushPose();pushed.add(p.getId());
        ps.mulPose(Axis.YP.rotationDegrees(frame));
        // Tips sideways around the seat, drops to the floor and slides clear of the chair.
        ps.translate(SHIFT*smooth(fall),(floor(p)+.25f-PIVOT)*fall+DrinkMotion.collapseBounce(t),0);
        ps.translate(0,PIVOT,0);
        ps.mulPose(Axis.ZP.rotationDegrees(-90*fall+DrinkMotion.collapseSway(t)));
        ps.translate(0,-PIVOT,0);
        ps.mulPose(Axis.YP.rotationDegrees(-frame));
    }
    public static void post(RenderLivingEvent.Post<?,?> event){
        if(pushed.remove(event.getEntity().getId()))event.getPoseStack().popPose();
    }

    /** Where the body lies: {centre, lying direction, facing}. */
    private static Vec3[] layout(Player p,float partial){
        float frame=180-yaw(p,partial);
        Vector3f side=new Vector3f(1,0,0).rotate(Axis.YP.rotationDegrees(frame));
        Vector3f front=new Vector3f(0,0,-1).rotate(Axis.YP.rotationDegrees(frame));
        Vec3 l=new Vec3(side.x(),0,side.z()),f=new Vec3(front.x(),0,front.z());
        Vec3 seat=p.getPosition(partial);
        Vec3 centre=seat.add(l.scale(SHIFT+.3f)).add(0,floor(p)+.25f,0);
        // The model's front is -Z in the renderer's frame; keep f pointing at the table.
        Vec3 face=Vec3.directionFromRotation(0,yaw(p,partial));
        if(face.dot(f)<0)f=f.scale(-1);
        return new Vec3[]{centre,l,f,seat};
    }

    // ------------------------------------------------------------------ camera

    /** Third-person shot for the local loser, or null while the view stays in first person. */
    public static Shot shot(Entity camera,float partial){
        Minecraft mc=Minecraft.getInstance();
        if(camera!=mc.player)return null;
        var pose=collapse(camera,partial);
        if(pose==null)return null;
        Player p=(Player)camera;float t=pose.time();
        Vec3[] k=layout(p,partial);Vec3 c=k[0],l=k[1],f=k[2];
        double floorY=c.y-.25;
        Vec3 pos,look;float roll=0,fov;
        Vec3 seat=k[3];
        if(t<WIDE){
            // Behind the drinker's shoulder, on the side he will fall to, looking across the
            // table at the Demônia; closes in slowly and rocks with the sway.
            float d=smooth(t/WIDE);
            pos=at(seat,l,f,.9f+.2f*d,-(2.9f-.6f*d),floorY+1.55-.2*d);
            look=at(seat,l,f,.45f,.6f,floorY+.85);
            roll=DrinkMotion.collapseSway(t)*.35f;
            fov=60;
        }else if(t<CRANE){
            // Low and square to the fall: the whole arc, chair included, crosses the frame
            // from the seat to the floor beside it. Shakes on impact.
            float d=(t-WIDE)/(CRANE-WIDE);
            pos=at(seat,l,f,1.1f,-(3.4f-.5f*smooth(d)),floorY+.75-.15*d);
            look=at(seat,l,f,1.05f,.2f,floorY+.5);
            float hit=t>=DrinkMotion.IMPACT&&t<DrinkMotion.IMPACT+8?(1-(t-DrinkMotion.IMPACT)/8f):0;
            roll=(float)Math.sin(t*3.1f)*2.5f*hit;
            look=look.add(0,Math.sin(t*2.3f)*.06*hit,0);
            fov=64;
        }else{
            // Crane: rises over the body and turns slowly while the room fades out.
            float d=Mth.clamp((t-CRANE)/(DrinkMotion.COLLAPSE-CRANE),0,1);
            float ang=(float)Math.toRadians(25+55*d);
            Vec3 orbit=l.scale(Math.cos(ang)*.35).add(f.scale(Math.sin(ang)*.35));
            pos=c.add(orbit).add(0,1.25+2.9*smooth(d),0);
            look=c.add(0,-.1,0);
            roll=0;fov=62;
        }
        pos=clear(p,look,pos);
        Vec3 dir=look.subtract(pos);
        float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(dir.y,Math.sqrt(dir.x*dir.x+dir.z*dir.z)));
        if(t>=CRANE)yaw+=(t-CRANE)*.35f;
        return new Shot(pos,yaw,Mth.clamp(pitch,-89.5f,89.5f),roll,fov);
    }
    private static Vec3 at(Vec3 seat,Vec3 l,Vec3 f,float side,float front,double y){
        Vec3 v=seat.add(l.scale(side)).add(f.scale(front));return new Vec3(v.x,y,v.z);
    }
    /** Keeps the camera on this side of walls and ceilings between it and the body. */
    private static Vec3 clear(Player p,Vec3 look,Vec3 want){
        var hit=p.level().clip(new ClipContext(look,want,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,p));
        if(hit.getType()==HitResult.Type.MISS)return want;
        Vec3 dir=want.subtract(look);double len=dir.length();
        double keep=Math.max(.6,hit.getLocation().distanceTo(look)-.3);
        return look.add(dir.scale(Math.min(1,keep/len)));
    }
    /**
     * Roll (degrees) of the loser's chair at a table: it rocks with the sway and tips over onto
     * its side with the fall, toward the same side as the body. 0 when nobody there is collapsing.
     */
    public static float chairRoll(Entity npc,float partial){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return 0;
        for(Player p:mc.level.players()){
            if(p.distanceToSqr(npc)>36)continue;
            var pose=collapse(p,partial);if(pose==null)continue;
            float t=pose.time(),fall=Mth.clamp(DrinkMotion.collapseFall(t)*1.2f,0,1);
            float rock=DrinkMotion.collapseSway(t)*.55f;
            float bounce=t>DrinkMotion.IMPACT-2&&t<DrinkMotion.IMPACT+10?(float)Math.sin((t-DrinkMotion.IMPACT+2)/12f*Math.PI)*6:0;
            // Kicked out the other way as he slides off, so it never lands on top of him.
            return rock*(1-fall)+86*fall-bounce*fall;
        }
        return 0;
    }
    /** Collapse time of the local player, or -1. */
    public static float time(float partial){
        Minecraft mc=Minecraft.getInstance();
        var pose=mc.player==null?null:collapse(mc.player,partial);
        return pose==null?-1:pose.time();
    }
    public static boolean filming(float partial){return time(partial)>=0;}
    public static void hand(RenderHandEvent event){if(filming(event.getPartialTick()))event.setCanceled(true);}

    /** Letterbox bars, the impact flash and dips at the cuts. */
    public static void overlay(GuiGraphics g,float partial){
        float t=time(partial);if(t<0)return;
        int W=g.guiWidth(),H=g.guiHeight();
        float bars=smooth(t/8f);
        if(bars>0){int h=Math.round(H*.12f*bars);g.fill(0,0,W,h,0xff000000);g.fill(0,H-h,W,H,0xff000000);}
        float cut=t>=WIDE&&t<WIDE+4?1-(t-WIDE)/4f:t>=CRANE&&t<CRANE+5?1-(t-CRANE)/5f:0;
        if(cut>0)g.fill(0,0,W,H,((int)(255*cut)<<24));
        float flash=t>=DrinkMotion.IMPACT&&t<DrinkMotion.IMPACT+5?1-(t-DrinkMotion.IMPACT)/5f:0;
        if(flash>0)g.fill(0,0,W,H,((int)(110*flash)<<24)|0xffffff);
        // Blurry drunk edges while still seated.
        if(t<WIDE){
            float k=t/WIDE;int a=(int)(60*k*(.7f+.3f*(float)Math.sin(t*.4f)));
            for(int i=0;i<10;i++){int e=Math.round((10-i)*W*.012f);g.fill(0,0,e,H,(a/4<<24)|0x1a0610);g.fill(W-e,0,W,H,(a/4<<24)|0x1a0610);}
        }
    }

    // ------------------------------------------------------------------ particles

    private static final Map<Integer,Float> lastTime=new HashMap<>();
    public static void tick(){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.isPaused()){lastTime.clear();return;}
        for(Player p:mc.level.players()){
            var pose=collapse(p,0);
            if(pose==null){lastTime.remove(p.getId());continue;}
            float t=pose.time();Float before=lastTime.put(p.getId(),t);
            Vec3[] k=layout(p,1);Vec3 c=k[0],l=k[1];
            var rnd=p.getRandom();
            if(before!=null&&before<DrinkMotion.IMPACT&&t>=DrinkMotion.IMPACT){
                for(int i=0;i<14;i++){
                    Vec3 at=c.add(l.scale(rnd.nextFloat()*1.6-.8));
                    mc.level.addParticle(ParticleTypes.POOF,at.x,at.y-.15,at.z,(rnd.nextFloat()-.5)*.12,.03,(rnd.nextFloat()-.5)*.12);
                }
            }
            if(t>DrinkMotion.SETTLE&&p.tickCount%3==0){
                // Little stars circling the head.
                Vec3 head=c.add(l.scale(.75));
                double a=p.tickCount*.35;
                mc.level.addParticle(ParticleTypes.ENCHANTED_HIT,head.x+Math.cos(a)*.35,head.y+.35,head.z+Math.sin(a)*.35,0,0,0);
            }
        }
    }
    private TavernCollapse(){}
}
