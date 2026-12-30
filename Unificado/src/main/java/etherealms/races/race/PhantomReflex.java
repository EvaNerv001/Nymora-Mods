package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.network.PhantomFxPacket;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** SERVIDOR: X da Kitsune (Reflexo Fantasma). Valores para balancear logo abaixo; a recarga fica em Skills. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class PhantomReflex {
    /** MODO DE TESTE: fica ligada até apertar X de novo, sem recarga e com esquivas infinitas. Para o jogo normal (5 s, 2 esquivas, 35 s), mude para false. */
    public static final boolean TEST_MODE = true;
    private static final int DURATION = 100, CHARGES = 2, TELEPORT_DELAY = 3, GRACE = 12;
    private static final double BEHIND = 3.0, MAX_ATTACKER_DISTANCE = 12.0;

    private static final class State { long end, graceUntil, tpAt; int charges = CHARGES; UUID attacker; LivingEntity target; }
    private static final Map<UUID, State> ACTIVE = new HashMap<>();

    public static boolean active(UUID id) { return ACTIVE.containsKey(id); }
    public static void forget(UUID id) { ACTIVE.remove(id); }
    public static void clearAll() { ACTIVE.clear(); }

    public static void activate(ServerPlayer p) {
        State s = new State(); s.end = p.level().getGameTime() + (TEST_MODE ? Integer.MAX_VALUE / 2 : DURATION);
        ACTIVE.put(p.getUUID(), s);
        fx(p, PhantomFxPacket.START, (int) (s.end - p.level().getGameTime()), p.position());
    }

    /** X de novo (só no modo de teste): desliga. */
    public static void deactivate(ServerPlayer p) {
        if (ACTIVE.remove(p.getUUID()) != null) fx(p, PhantomFxPacket.END, 0, p.position());
    }

    /** Roda (V): carinho/chamar na raposa que já está ativa. */
    public static void interact(ServerPlayer p, int phase) { if (active(p.getUUID())) fx(p, phase, 0, p.position()); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void damage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = ACTIVE.get(p.getUUID());
        if (s == null || !"kitsune".equals(ModData.race(p))) return;
        var src = e.getSource();
        if (!(src.getEntity() instanceof LivingEntity a) || a == p || a.level() != p.level() || src.is(DamageTypes.THORNS)) return;   // ambiente: sem evasão
        long now = p.level().getGameTime();
        if (now < s.graceUntil) { if (a.getUUID().equals(s.attacker)) e.setCanceled(true); return; }   // o MESMO ataque não gasta 2 cargas
        if (s.charges <= 0 || now >= s.end || e.getAmount() <= 0F || p.invulnerableTime > 10 || p.isDamageSourceBlocked(src)) return;
        e.setCanceled(true);
        if (!TEST_MODE) s.charges--; s.graceUntil = now + GRACE; s.attacker = a.getUUID(); s.target = a; s.tpAt = now + TELEPORT_DELAY;
        fx(p, PhantomFxPacket.DODGE, TELEPORT_DELAY, p.position());
        p.level().playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.9F, 1.4F);
    }

    /** Todo tick do servidor (RacePowers). */
    public static void tick(MinecraftServer srv) {
        for (var it = ACTIVE.entrySet().iterator(); it.hasNext();) {
            var en = it.next(); State s = en.getValue();
            ServerPlayer p = srv.getPlayerList().getPlayer(en.getKey());
            if (p == null || !p.isAlive() || !"kitsune".equals(ModData.race(p))) { if (p != null) fx(p, PhantomFxPacket.END, 0, p.position()); it.remove(); continue; }
            long now = p.level().getGameTime();
            if (s.tpAt > 0 && now >= s.tpAt) {
                s.tpAt = 0;
                teleport(p, s.target);
                s.target = null;
                int left = s.charges > 0 ? (int) Math.max(0, s.end - now) : 0;   // ticks que o espírito ainda fica (0 = não volta)
                fx(p, PhantomFxPacket.ARRIVE, left, p.position());
            }
            if (s.tpAt == 0 && now >= s.graceUntil && (now >= s.end || s.charges <= 0)) { fx(p, PhantomFxPacket.END, 0, p.position()); it.remove(); }
        }
    }

    /** Atrás do atacante; senão ao lado; senão não teleporta (o ataque já foi cancelado). */
    private static void teleport(ServerPlayer p, LivingEntity a) {
        if (a == null || !a.isAlive() || a.level() != p.level() || p.distanceTo(a) > MAX_ATTACKER_DISTANCE || !sees(p, p.getEyePosition(), a.getEyePosition())) return;
        float yaw = a.getYRot() * Mth.DEG_TO_RAD;
        Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), side = new Vec3(-f.z, 0, f.x);
        Vec3[] offsets = {f.scale(-BEHIND), f.scale(-2.5), f.scale(-2), side.scale(BEHIND), side.scale(-BEHIND), side.scale(2), side.scale(-2)};
        ServerLevel lv = p.serverLevel();
        for (Vec3 o : offsets) for (int dy : new int[]{0, 1, -1}) {
            Vec3 pos = a.position().add(o).add(0, dy, 0);
            if (!safe(lv, p, pos) || !sees(p, a.getEyePosition(), pos.add(0, p.getEyeHeight(), 0))) continue;
            Vec3 to = a.getEyePosition().subtract(pos.add(0, p.getEyeHeight(), 0));
            float ry = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90F;
            float rx = (float) -(Mth.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * Mth.RAD_TO_DEG);
            p.stopRiding();
            p.teleportTo(lv, pos.x, pos.y, pos.z, ry, rx);
            p.resetFallDistance();
            return;
        }
    }

    private static boolean sees(ServerPlayer p, Vec3 from, Vec3 to) {
        return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    private static boolean safe(ServerLevel lv, ServerPlayer p, Vec3 pos) {
        AABB box = p.getDimensions(p.getPose()).makeBoundingBox(pos);
        if (!lv.getWorldBorder().isWithinBounds(box) || !lv.noCollision(p, box) || lv.containsAnyLiquid(box)) return false;
        if (lv.noCollision(p, box.move(0, -1.01, 0))) return false;   // precisa de chão
        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY - 0.2, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState st = lv.getBlockState(b);
            if (st.is(Blocks.FIRE) || st.is(Blocks.SOUL_FIRE) || st.is(Blocks.LAVA) || st.is(Blocks.MAGMA_BLOCK) || st.is(Blocks.CAMPFIRE)
                || st.is(Blocks.SOUL_CAMPFIRE) || st.is(Blocks.CACTUS) || st.is(Blocks.POWDER_SNOW) || st.is(Blocks.SWEET_BERRY_BUSH)) return false;
        }
        return true;
    }

    private static void fx(ServerPlayer p, int type, int ticks, Vec3 at) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new PhantomFxPacket(p.getId(), type, ticks, at.x, at.y, at.z));
    }

    /** Quem passa a ver o jogador durante a habilidade também recebe o espírito. */
    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking e) {
        if (!(e.getTarget() instanceof ServerPlayer t) || !(e.getEntity() instanceof ServerPlayer w)) return;
        State s = ACTIVE.get(t.getUUID());
        if (s == null || s.charges <= 0) return;
        PacketDistributor.sendToPlayer(w, new PhantomFxPacket(t.getId(), PhantomFxPacket.START, (int) Math.max(0, s.end - t.level().getGameTime()), t.getX(), t.getY(), t.getZ()));
    }
    private PhantomReflex() {}
}
