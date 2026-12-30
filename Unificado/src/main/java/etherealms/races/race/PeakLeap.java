package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.network.PeakLeapPacket;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class PeakLeap {
    private static final Map<UUID, Jump> ACTIVE = new HashMap<>();
    private static final class Jump {
        int power, ticks, cue, launchTick = -1, duration;
        boolean airborne, protectedFall;
        double origin, last, apex, speed, height;
    }

    private static boolean valid(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isSleeping()
                && !p.isInWaterOrBubble() && !p.isInLava() && !p.isFallFlying()
                && !p.getAbilities().flying && !p.onClimbable() && "satyr".equals(ModData.race(p));
    }

    static boolean active(ServerPlayer p) { return ACTIVE.containsKey(p.getUUID()); }

    static boolean start(ServerPlayer p) {
        if (!valid(p) || !p.onGround() || ACTIVE.containsKey(p.getUUID())) return false;
        Jump j = new Jump();
        j.duration = CrystalConfig.PEAK_CHARGE.get();
        ACTIVE.put(p.getUUID(), j);
        cue(p, j, 0);
        return true;
    }

    private static void cue(ServerPlayer p, Jump j, int time) {
        j.cue = time;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new PeakLeapPacket(p.getId(), time, j.power));
    }

    // Resolve o impulso inicial pela recorrência vertical vanilla. Sem corrigir a posição em voo.
    static double speed(double height, double gravity) {
        double lo = 0, hi = 3.6;
        for (int i=0; i<18; i++) {
            double mid = (lo+hi)*.5, y=0;
            for (double v=mid; v>0 && y<height; v=(v-gravity)*.98) y+=v;
            if (y<height) lo=mid; else hi=mid;
        }
        return hi;
    }

    public static void release(ServerPlayer p, boolean abort) {
        Jump j = ACTIVE.get(p.getUUID());
        if (j==null || j.launchTick>=0) return;
        if (abort || !valid(p) || !p.onGround()) { cancel(p); return; }
        double power = Math.min(1.0, (double)j.ticks/j.duration);
        j.power = (int)Math.round(power*100);
        double maxHeight = CrystalConfig.PEAK_HEIGHT.get(), maxDistance = CrystalConfig.PEAK_DISTANCE.get();
        double distance = maxDistance - (1-power)*Math.max(0,maxDistance-CrystalConfig.PEAK_MIN_DISTANCE.get());
        j.launchTick = j.ticks;
        j.origin = j.apex = j.last = p.getY();
        j.height = maxHeight - (1-power)*Math.max(0,maxHeight-CrystalConfig.PEAK_MIN_HEIGHT.get());
        double gravity = Math.max(.01, p.getGravity());
        j.speed = speed(j.height, gravity);
        double drag = 1, travel = 0, y = 0, vy = j.speed;
        for (int i=0; i<100 && y>=0; i++) {
            travel += drag;
            drag *= i==0 ? .546 : .91;
            y += vy;
            vy = (vy-gravity)*.98;
        }
        double forward = Math.min(3.5, distance/travel);
        double yaw = Math.toRadians(p.getYRot());
        p.setDeltaMovement(-Math.sin(yaw)*forward, j.speed, Math.cos(yaw)*forward);
        p.hurtMarked = true;
        SkillEffects.peakLaunched(p);
        dust(p, 6);
        cue(p,j,250);
    }

    static void dust(ServerPlayer p, int count) {
        var state = p.level().getBlockState(p.getOnPos());
        if (state.isAir() || !state.getFluidState().isEmpty()) return;
        ((ServerLevel)p.level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,state),
                p.getX(),p.getY()+.06,p.getZ(),count,.19,.035,.19,.045);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Jump j = ACTIVE.get(p.getUUID());
        if (j == null) return;
        if (!valid(p)) { cancel(p); return; }
        if (j.launchTick<0) {
            if (!p.onGround()) cancel(p);
            else if (j.ticks<j.duration && ++j.ticks==j.duration) cue(p,j,200);
            return;
        }
        if (++j.ticks-j.launchTick>200) { cancel(p); return; }
        double dy = p.getY()-j.last;
        j.last = p.getY();
        j.apex = Math.max(j.apex,j.last);
        if (!p.onGround()) j.airborne = true;
        if (!j.airborne) {
            if (j.ticks-j.launchTick>15) cancel(p);
            return;
        }
        if (p.onGround()) {
            ACTIVE.remove(p.getUUID());
            dust(p,8);
            cue(p,j,1375);
            return;
        }
        if (Math.abs(dy)<1.e-5) return;
        int target = dy>0 ? (int)(250+600*(1-Math.min(1,dy/j.speed)))
                : (int)(850+500*Math.min(1,-dy/j.speed));
        if (target >= j.cue+120 || (j.cue<850 && target>=850)) cue(p,j,target);
    }

    @SubscribeEvent public static void fall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Jump j = ACTIVE.get(p.getUUID());
        if (j == null || !j.airborne || j.protectedFall || !valid(p)) return;
        j.protectedFall = true;
        // Desconta apenas parte da subida real. Uma queda adicional continua contando.
        double rise = Math.min(j.height, Math.max(0,j.apex-j.origin));
        e.setDistance(Math.max(0F,e.getDistance()-(float)(.80*rise)));
    }

    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer p && e.getEntity() instanceof ServerPlayer viewer) {
            Jump j=ACTIVE.get(p.getUUID());
            if (j!=null) PacketDistributor.sendToPlayer(viewer,new PeakLeapPacket(p.getId(),j.launchTick<0 ? 200*j.ticks/j.duration : j.cue,j.power));
        }
    }

    private static void cancel(ServerPlayer p) {
        Jump j=ACTIVE.remove(p.getUUID());
        if (j!=null) cue(p,j,-1);
    }
    @SubscribeEvent public static void death(LivingDeathEvent e) {
        if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer p) cancel(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) cancel(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { ACTIVE.remove(e.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { ACTIVE.clear(); }
    private PeakLeap() {}
}