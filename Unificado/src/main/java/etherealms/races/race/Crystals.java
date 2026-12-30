package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.network.CrystalPacket;
import etherealms.races.network.SkillCooldownPacket;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** SERVIDOR: dono da duração, integridade, proteção e recarga da Pele Endurecida (X do Draconato). */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class Crystals {
    public static final int REGIONS = 9;
    private static final class State {
        long start, end;
        int slot;
        final double capacity = CrystalConfig.INTEGRITY.get();
        double remaining = capacity;
    }
    private static final Map<UUID, State> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> READY = new HashMap<>();

    static void use(ServerPlayer sp, int slot) {
        long now = sp.level().getGameTime(), max = Skills.testing() ? 0 : CrystalConfig.COOLDOWN.get() * 20L;
        if (ACTIVE.containsKey(sp.getUUID())) { sp.displayClientMessage(Component.literal("§7Pele Endurecida já ativa"), true); return; }
        long rem = READY.getOrDefault(sp.getUUID(), 0L) - now;
        if (rem > 0 && rem <= max) { PacketDistributor.sendToPlayer(sp, new SkillCooldownPacket(slot, (int) rem, (int) max)); return; }
        State s = new State();
        s.start = now; s.end = now + CrystalConfig.DURATION.get() * 20L; s.slot = slot;
        ACTIVE.put(sp.getUUID(), s);
        send(sp, s, false);
    }
    // 0 intacta, 1 gasta, 2 frágil. 3 só acompanha o pacote de término por ruptura.
    private static int stage(State s) {
        if (s.remaining <= 0) return 3;
        return s.remaining <= s.capacity / 3 ? 2 : s.remaining <= 2 * s.capacity / 3 ? 1 : 0;
    }

    // Dois bits de estágio e seis de desgaste no mesmo VarInt do pacote existente.
    private static int visual(State s) {
        int lost = (int)Math.floor((1 - s.remaining / s.capacity) * CrystalState.WEAR_STEPS);
        return (lost << 2) | stage(s);
    }

    private static CrystalPacket packet(ServerPlayer sp, State s, boolean ending) {
        return new CrystalPacket(sp.getId(), visual(s), (int)(sp.level().getGameTime() - s.start), ending);
    }

    private static void send(ServerPlayer sp, State s, boolean ending) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, packet(sp, s, ending));
    }

    private static boolean physical(DamageSource src) {
        if (src.is(DamageTypeTags.IS_FIRE) || src.is(DamageTypeTags.BYPASSES_ARMOR)) return false;
        return src.is(DamageTypes.PLAYER_ATTACK) || src.is(DamageTypes.MOB_ATTACK)
            || src.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || src.is(DamageTypes.STING)
            || src.is(DamageTypes.ARROW) || src.is(DamageTypes.TRIDENT)
            || src.is(DamageTypes.MOB_PROJECTILE) || src.is(DamageTypes.THROWN)
            || src.is(DamageTypes.FALLING_BLOCK) || src.is(DamageTypes.FALLING_ANVIL)
            || src.is(DamageTypes.FALLING_STALACTITE) || src.is(DamageTypes.CACTUS)
            || src.is(DamageTypes.SWEET_BERRY_BUSH) || src.is(DamageTypes.EXPLOSION)
            || src.is(DamageTypes.PLAYER_EXPLOSION);
    }

    // O impacto bruto desgasta a pele. Só a parte coberta reduz o dano já mitigado.
    private static float absorb(State s, float raw, float incoming, double fraction) {
        double covered = Math.min(s.remaining, raw);
        s.remaining -= covered;
        return (float)(incoming * (1 - fraction * covered / raw));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void damage(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        State s = ACTIVE.get(sp.getUUID());
        if (s == null || !physical(e.getSource())) return;
        if (sp.level().getGameTime() >= s.end || !"draconian".equals(ModData.race(sp))) {
            finish(sp);
            return;
        }
        float raw = e.getOriginalDamage(), incoming = e.getNewDamage();
        if (!(raw > 0 && incoming > 0) || !Float.isFinite(raw) || !Float.isFinite(incoming)) return;
        int before = visual(s);
        e.setNewDamage(absorb(s, raw, incoming, CrystalConfig.ABSORB.get()));
        if (s.remaining <= 0) finish(sp);
        else if (visual(s) != before) send(sp, s, false);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        State s = ACTIVE.get(sp.getUUID());
        if (s == null) return;
        long now = sp.level().getGameTime();
        if (now >= s.end || !"draconian".equals(ModData.race(sp))) finish(sp);
    }

    private static void finish(ServerPlayer sp) {
        State s = ACTIVE.remove(sp.getUUID());
        if (s == null) return;
        send(sp, s, true);
        int max = Skills.testing() ? 0 : CrystalConfig.COOLDOWN.get() * 20;
        READY.put(sp.getUUID(), sp.level().getGameTime() + max);
        if (max > 0) PacketDistributor.sendToPlayer(sp, new SkillCooldownPacket(s.slot, max, max));
    }

    @SubscribeEvent public static void death(LivingDeathEvent e) { if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer sp) finish(sp); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { if (e.getEntity() instanceof ServerPlayer sp) finish(sp); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp && ACTIVE.containsKey(sp.getUUID())) PacketDistributor.sendToPlayer(sp, packet(sp, ACTIVE.get(sp.getUUID()), false));
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer t && e.getEntity() instanceof ServerPlayer v && ACTIVE.containsKey(t.getUUID())) PacketDistributor.sendToPlayer(v, packet(t, ACTIVE.get(t.getUUID()), false));
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { ACTIVE.clear(); READY.clear(); }
    private Crystals() {}
}
