package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.network.CrystalPacket;
import etherealms.races.network.SkillCooldownPacket;
import java.util.*;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** SERVIDOR: dono da duração, resistência por região, proteção e recarga da Cristalização Dracônica (X do Draconato). */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class Crystals {
    public static final int REGIONS = 9;
    private static final class State { long start, end; int slot; final float[] hp = new float[REGIONS], max = new float[REGIONS]; }
    private static final Map<UUID, State> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> READY = new HashMap<>();

    static void use(ServerPlayer sp, int slot) {
        long now = sp.level().getGameTime(), max = CrystalConfig.COOLDOWN.get() * 20L;
        if (ACTIVE.containsKey(sp.getUUID())) { sp.displayClientMessage(Component.literal("§7Cristalização já ativa"), true); return; }
        long rem = READY.getOrDefault(sp.getUUID(), 0L) - now;
        if (rem > 0 && rem <= max) { PacketDistributor.sendToPlayer(sp, new SkillCooldownPacket(slot, (int) rem, (int) max)); return; }
        State s = new State();
        s.start = now; s.end = now + CrystalConfig.DURATION.get() * 20L; s.slot = slot;
        for (int i = 0; i < REGIONS; i++) s.hp[i] = s.max[i] = 3;   // 3 estágios de quebra por região
        ACTIVE.put(sp.getUUID(), s);
        send(sp, s, false);
        sound(sp, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7F);
    }
    /** 0 intacta, 1 danificada, 2 parcial, 3 destruída. A resistência só desce, então região destruída não volta. */
    private static int stage(State s, int i) { float f = s.hp[i] / s.max[i]; return f <= 0.001F ? 3 : f <= 0.34F ? 2 : f <= 0.7F ? 1 : 0; }
    private static int pack(State s) { int v = 0; for (int i = 0; i < REGIONS; i++) v |= stage(s, i) << (i * 2); return v; }
    private static CrystalPacket packet(ServerPlayer sp, State s, boolean ending) { return new CrystalPacket(sp.getId(), pack(s), (int) (sp.level().getGameTime() - s.start), ending); }
    private static void send(ServerPlayer sp, State s, boolean ending) { PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, packet(sp, s, ending)); }

    private static final net.minecraft.resources.ResourceLocation ARMOR_ID = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "draconic_crystal");

    /** Pontos de armadura que os cristais valem AGORA (ferro = 15), conforme regiões, estágios e crescimento. */
    private static float points(ServerPlayer sp, State s) {
        double total = 0, left = 0;
        var prot = CrystalConfig.STAGE_PROT.get();
        for (int i = 0; i < REGIONS; i++) {
            total += s.max[i];
            int st = stage(s, i);
            if (st < 3) left += s.max[i] * (st < prot.size() ? prot.get(st) : 1.0);
        }
        float grown = Math.min(1F, (sp.level().getGameTime() - s.start) / (float) (CrystalConfig.GROW.get() * 20));
        return (float) (CrystalConfig.ARMOR.get() * CrystalConfig.ABSORB.get() * (left / total) * grown);
    }

    /** Pontos na BARRA de armadura (o jogo só usa/mostra até 20). A redução real é calculada em damage(). */
    private static void armor(ServerPlayer sp, State s) {
        var a = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        if (a == null) return;
        var old = a.getModifier(ARMOR_ID);
        double had = old == null ? 0 : old.amount();
        double add = Math.floor(Math.max(0, Math.min(points(sp, s), 20 - (a.getValue() - had))));
        if (add != had) a.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(ARMOR_ID, add, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
    }

    /** EMPILHA: dano com a armadura vestida (sem os pontos da barra) e, em cima, uma segunda camada de ferro (os cristais). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void damage(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        State s = ACTIVE.get(sp.getUUID());
        float in = e.getNewDamage(), raw = e.getOriginalDamage();
        if (s == null || in <= 0 || raw <= 0 || e.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) return;
        var mod = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).getModifier(ARMOR_ID);
        float total = sp.getArmorValue(), own = (float) Math.max(0, total - (mod == null ? 0 : mod.amount()));
        float tough = (float) sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        float undo = CombatRules.getDamageAfterAbsorb(sp, raw, e.getSource(), own, tough) / CombatRules.getDamageAfterAbsorb(sp, raw, e.getSource(), total, tough);
        float layer = CombatRules.getDamageAfterAbsorb(sp, raw, e.getSource(), points(sp, s), 0F) / raw;
        e.setNewDamage(in * undo * layer);
        int steps = raw < 3F ? CrystalConfig.WEAK.get() : raw < 7F ? CrystalConfig.NORMAL.get() : CrystalConfig.STRONG.get();
        int before = pack(s);
        List<Integer> order = new ArrayList<>();
        while (steps > 0) {   // regiões sorteadas; só repete no mesmo golpe depois de passar por todas
            if (order.isEmpty()) for (int i = 0; i < REGIONS; i++) if (s.hp[i] > 0) order.add(i);
            if (order.isEmpty()) break;
            int i = order.remove(sp.getRandom().nextInt(order.size()));
            if (s.hp[i] > 0) { s.hp[i]--; steps--; }
        }
        int after = pack(s);
        if (after != before) {
            send(sp, s, false);
            for (int i = 0; i < REGIONS; i++) if ((after >> i * 2 & 3) != (before >> i * 2 & 3)) burst(sp, i, (after >> i * 2 & 3) * 8);
            sound(sp, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9F);
            sound(sp, SoundEvents.GLASS_BREAK, 1.3F);
        }
    }

    /** Partículas na posição aproximada da região (segue a rotação do corpo). */
    private static void burst(ServerPlayer sp, int region, int n) {
        double[] side = {-.4, .4, -.45, .45, -.45, .45, 0, -.15, .15}, up = {1.45, 1.45, 1.15, 1.15, .8, .8, 1.15, .5, .5};
        double yaw = Math.toRadians(sp.yBodyRot), back = region == 6 ? .25 : 0;
        double x = sp.getX() + Math.cos(yaw) * side[region] + Math.sin(yaw) * back, z = sp.getZ() + Math.sin(yaw) * side[region] - Math.cos(yaw) * back;
        ((ServerLevel) sp.level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), x, sp.getY() + up[region], z, n, 0.08, 0.1, 0.08, 0.08);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        State s = ACTIVE.get(sp.getUUID());
        if (s == null) return;
        long now = sp.level().getGameTime();
        boolean broken = true;
        for (float h : s.hp) broken &= h <= 0;
        if (broken || now >= s.end || !"draconian".equals(ModData.race(sp))) { finish(sp); return; }
        armor(sp, s);
        if (now % 10 == 0) for (int i = 0; i < REGIONS; i++) if (stage(s, i) == 2) burst(sp, i, 2);
        if ((now - s.start) % 8 == 0 && now - s.start < CrystalConfig.GROW.get() * 20) {
            sound(sp, SoundEvents.AMETHYST_BLOCK_PLACE, 0.8F + (now - s.start) / 80F);
            ((ServerLevel) sp.level()).sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1, sp.getZ(), 3, 0.3, 0.6, 0.3, 0.01);
        }
    }

    private static void finish(ServerPlayer sp) {
        State s = ACTIVE.remove(sp.getUUID());
        if (s == null) return;
        var a = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        if (a != null) a.removeModifier(ARMOR_ID);
        send(sp, s, true);
        shards(sp, 30);
        sound(sp, SoundEvents.AMETHYST_BLOCK_BREAK, 0.6F);
        int max = CrystalConfig.COOLDOWN.get() * 20;
        READY.put(sp.getUUID(), sp.level().getGameTime() + max);
        if (max > 0) PacketDistributor.sendToPlayer(sp, new SkillCooldownPacket(s.slot, max, max));
    }
    private static void shards(ServerPlayer sp, int n) {
        ((ServerLevel) sp.level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), sp.getX(), sp.getY() + 1.1, sp.getZ(), n, 0.35, 0.45, 0.35, 0.05);
    }
    private static void sound(ServerPlayer sp, SoundEvent s, float pitch) { sp.level().playSound(null, sp.blockPosition(), s, SoundSource.PLAYERS, 0.9F, pitch); }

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
