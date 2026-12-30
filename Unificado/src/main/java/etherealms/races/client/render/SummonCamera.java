package etherealms.races.client.render;

import etherealms.races.EtherealmsRaces;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** Local camera track. Never changes the selected perspective, camera entity or key bindings. */
@EventBusSubscriber(modid = EtherealmsRaces.ID, value = Dist.CLIENT)
public final class SummonCamera {
    public record Shot(Vec3 position, Vec3 focus) {}
    public record Frame(Vec3 position, float yaw, float pitch, boolean detached) {}
    @FunctionalInterface public interface Track { Shot sample(float ticks); }
    private record Scene(Entity anchor, int caster, long born, int duration, Track track) {}
    private static Scene current;

    public static void start(Entity anchor, int caster, long born, int duration, Track track) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId()==caster && mc.getCameraEntity()==mc.player
                && mc.level==anchor.level() && mc.level.getGameTime()-born < 10)
            current = new Scene(anchor,caster,born,duration,track);
    }

    public static void end(Entity anchor) {
        if (current!=null && current.anchor==anchor) current=null;
    }

    static boolean active() {
        if (current==null) return false;
        var mc=Minecraft.getInstance();
        if (current.anchor.isRemoved() || mc.level!=current.anchor.level() || mc.player==null
                || mc.player.getId()!=current.caster || mc.getCameraEntity()!=mc.player
                || !mc.player.isAlive() || mc.player.isSpectator() || mc.player.hurtTime>0
                || mc.level.getGameTime()-current.born>=current.duration) current=null;
        return current!=null;
    }

    @SubscribeEvent
    public static void hideRitualHud(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        if(active() && current.anchor instanceof etherealms.races.entity.UnholyPortalEntity circle
            && (circle.phase()==etherealms.races.entity.DemonSuccession.WRITE
             || circle.phase()==etherealms.races.entity.DemonSuccession.AWAKEN)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void input(MovementInputUpdateEvent e) {
        if (!active() || e.getEntity()!=Minecraft.getInstance().player) return;
        var input=e.getInput();
        if (input.shiftKeyDown) { current=null; return; }
        input.leftImpulse=input.forwardImpulse=0;
        input.up=input.down=input.left=input.right=input.jumping=false;
    }

    public static Frame frame(Camera camera, Entity actor, float partial) {
        if (!active() || actor!=Minecraft.getInstance().player) return null;
        float t=actor.level().getGameTime()-current.born+partial;
        float w=DemonMotion.smooth(t/23)*DemonMotion.smooth((current.duration-t)/19);
        if (w<=0) return null;
        Shot shot=current.track.sample(t);
        Vec3 eye=actor.getEyePosition(partial);
        Vec3 pos=camera.getPosition().lerp(shot.position,w);
        Vec3 ray=pos.subtract(eye);
        if (ray.lengthSqr()>0.001) {
            double safe=ray.length();
            for (int i=0;i<9;i++) {
                Vec3 offset=i==8 ? Vec3.ZERO : new Vec3((i&1)==0?-.13:.13,(i&2)==0?-.13:.13,(i&4)==0?-.13:.13);
                Vec3 from=eye.add(offset);
                var hit=actor.level().clip(new ClipContext(from,pos.add(offset),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,actor));
                if (hit.getType()==HitResult.Type.BLOCK) safe=Math.min(safe,from.distanceTo(hit.getLocation())-.24);
            }
            if (safe<=.05) { current=null; return null; }
            pos=eye.add(ray.normalize().scale(safe));
        }
        Vec3 look=shot.focus.subtract(pos);
        float yaw=(float)Math.toDegrees(Math.atan2(-look.x,look.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(look.y,look.horizontalDistance()));
        return new Frame(pos,Mth.rotLerp(w,camera.getYRot(),yaw),Mth.lerp(w,camera.getXRot(),pitch),
            camera.isDetached() || pos.distanceToSqr(eye)>.55);
    }
}
