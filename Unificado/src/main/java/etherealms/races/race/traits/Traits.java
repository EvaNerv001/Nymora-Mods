package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import etherealms.races.data.ModData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Núcleo do sistema racial: registro das raças, eventos comuns, atributos temporários, estado salvo e consultas de ambiente. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class Traits {
    private static final Map<String, RacePassive> BY_RACE = Map.ofEntries(
        Map.entry("elf", new ElfTraits()), Map.entry("human", new HumanTraits()), Map.entry("kitsune", new KitsuneTraits()),
        Map.entry("draconian", new DraconianTraits()), Map.entry("fairy", new FairyTraits()), Map.entry("oni", new OniTraits()),
        Map.entry("orc", new OrcTraits()), Map.entry("feline", new FelineTraits()), Map.entry("slime", new SlimeTraits()),
        Map.entry("unicorn", new UnicornTraits()), Map.entry("celestial", new CelestialTraits()),
        Map.entry("merling", new MerlingTraits()), Map.entry("naga", new NagaTraits()), Map.entry("satyr", new SatyrTraits()),
        Map.entry("demon", new DemonTraits()), Map.entry("dwarf", new DwarfTraits()));
    private static final RacePassive NONE = new RacePassive() {};
    /** Ligado por SkillEffects enquanto uma habilidade racial causa dano. */
    public static boolean skillDamage;

    public static RacePassive of(Player p) { return BY_RACE.getOrDefault(ModData.race(p), NONE); }
    static boolean is(Object e, String race) { return e instanceof Player p && race.equals(ModData.race(p)); }

    // ---------------- ciclo ----------------
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        String race = ModData.race(p);
        CompoundTag d = data(p);
        if (!race.equals(d.getString("nym_race"))) { clear(p); d.putString("nym_race", race); }   // trocou de raça: zera tudo da anterior
        if (p.isSpectator()) return;
        RacePassive r = of(p);
        r.fast(p);
        if (p.tickCount % 10 == 0) r.tick(p);
    }

    private static final List<Holder<Attribute>> USED = List.of(Attributes.ARMOR, Attributes.ATTACK_DAMAGE, Attributes.ATTACK_KNOCKBACK,
        Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.SAFE_FALL_DISTANCE, Attributes.STEP_HEIGHT, Attributes.SNEAKING_SPEED,
        Attributes.BLOCK_INTERACTION_RANGE, Attributes.ENTITY_INTERACTION_RANGE, Attributes.WATER_MOVEMENT_EFFICIENCY,
        Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, NeoForgeMod.SWIM_SPEED);

    /** Remove tudo que o sistema racial colocou no jogador (modificadores, estado salvo, visão noturna própria). */
    static void clear(ServerPlayer p) {
        for (Holder<Attribute> a : USED) {
            AttributeInstance i = p.getAttribute(a);
            if (i == null) continue;
            for (AttributeModifier m : new ArrayList<>(i.getModifiers()))
                if (m.id().getNamespace().equals(EtherealmsRaces.ID) && m.id().getPath().startsWith("trait_")) i.removeModifier(m.id());
        }
        CompoundTag d = data(p);
        for (String k : new ArrayList<>(d.getAllKeys())) if (k.startsWith("nym_")) d.remove(k);
        nightSight(p, false);
    }

    // ---------------- atributos (temporários, nunca acumulam) ----------------
    static void add(ServerPlayer p, Holder<Attribute> attr, String key, double amount) { mod(p, attr, key, amount, AttributeModifier.Operation.ADD_VALUE); }
    static void mul(ServerPlayer p, Holder<Attribute> attr, String key, double amount) { mod(p, attr, key, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL); }
    private static void mod(ServerPlayer p, Holder<Attribute> attr, String key, double amount, AttributeModifier.Operation op) {
        AttributeInstance i = p.getAttribute(attr);
        if (i == null) return;
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "trait_" + key);
        AttributeModifier old = i.getModifier(id);
        if (amount == 0) { if (old != null) i.removeModifier(id); return; }
        if (old == null || old.amount() != amount) i.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
    }

    // ---------------- estado salvo no jogador (persiste ao reconectar; zera na morte) ----------------
    static CompoundTag data(Player p) { return p.getPersistentData(); }
    static long now(Player p) { return p.level().getGameTime(); }
    static boolean running(Player p, String key) { return data(p).getLong("nym_" + key) > now(p); }
    static void start(Player p, String key, int ticks) { data(p).putLong("nym_" + key, now(p) + ticks); }
    /** Avisa na barra de ação quando uma condição começa ou termina. */
    static void status(ServerPlayer p, String key, boolean active) {
        CompoundTag d = data(p);
        if (d.getBoolean("nym_s_" + key) == active) return;
        d.putBoolean("nym_s_" + key, active);
        p.displayClientMessage(Component.translatable("etherealms.trait." + key + (active ? ".on" : ".off")), true);
    }
    static void effect(ServerPlayer p, Holder<net.minecraft.world.effect.MobEffect> e, int ticks, int amp) { p.addEffect(new MobEffectInstance(e, ticks, amp, true, false, true)); }
    /** Visão noturna própria das raças (ambiente + sem partículas): só remove a que ela mesma colocou. */
    static void nightSight(ServerPlayer p, boolean on) {
        MobEffectInstance c = p.getEffect(MobEffects.NIGHT_VISION);
        if (on) { if (c == null || c.getDuration() < 240) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false, false)); }
        else if (c != null && c.isAmbient() && !c.isVisible() && c.getDuration() <= 320) p.removeEffect(MobEffects.NIGHT_VISION);
    }

    // ---------------- ambiente ----------------
    private static Biome biome(Player p) { return p.level().getBiome(p.blockPosition()).value(); }
    /** Frio intenso: bioma/altitude em que neva, ou neve fofa. Perto de fogo (luz de bloco 12+) ou no Nether não conta. */
    static boolean cold(Player p) {
        if (p.level().dimensionType().ultraWarm()) return false;
        if (p.isFreezing()) return true;
        return biome(p).coldEnoughToSnow(p.blockPosition()) && p.level().getBrightness(LightLayer.BLOCK, p.blockPosition()) < 12;
    }
    /** Muito quente: Nether, deserto/savana/badlands (temperatura 1,5+) ou lava. Dentro d'água não conta. */
    static boolean hot(Player p) {
        if (p.isInLava()) return true;
        if (p.isInWater()) return false;
        return p.level().dimensionType().ultraWarm() || biome(p).getBaseTemperature() >= 1.5F;
    }
    static boolean arid(Player p) { return hot(p) && !biome(p).hasPrecipitation(); }
    static boolean dark(Player p) { return p.level().getMaxLocalRawBrightness(p.blockPosition()) < 7; }
    /** Teto baixo (2 blocos de vão). */
    static boolean lowCeiling(Player p) { return solid(p, p.blockPosition().above(2)); }
    static boolean solid(Player p, BlockPos pos) { return !p.level().getBlockState(pos).getCollisionShape(p.level(), pos).isEmpty(); }
    static boolean vegetation(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.CROPS)
            || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.MOSS_BLOCK);
    }
    static List<BlockPos> scan(Player p, int r, int max, Predicate<BlockState> test) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos c = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 5, r))) {
            if (test.test(p.level().getBlockState(pos))) { out.add(pos.immutable()); if (out.size() >= max) break; }
        }
        return out;
    }
    /** Partícula que SÓ este jogador vê (percepção). */
    static void sense(ServerPlayer p, ParticleOptions fx, double x, double y, double z) {
        ((ServerLevel) p.level()).sendParticles(p, fx, true, x, y, z, 4, 0.2, 0.2, 0.2, 0.0);
    }

    // ---------------- dano ----------------
    static boolean fire(DamageSource s) { return s.is(DamageTypeTags.IS_FIRE); }
    static boolean freezing(DamageSource s) { return s.is(DamageTypeTags.IS_FREEZING); }
    static boolean magic(DamageSource s) { return s.is(DamageTypes.MAGIC) || s.is(DamageTypes.INDIRECT_MAGIC); }
    /** Golpes, projéteis, explosões, quedas. */
    static boolean physical(DamageSource s) { return s.is(DamageTypes.FALL) || (!s.is(DamageTypeTags.BYPASSES_ARMOR) && !fire(s) && !freezing(s)); }
    static boolean melee(ServerPlayer p, DamageSource s) { return !skillDamage && s.getDirectEntity() == p; }
    static boolean arcane(DamageSource s) { return skillDamage || magic(s); }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent e) {
        if (e.getEntity().level().isClientSide) return;
        float amount = e.getAmount();
        if (e.getSource().getEntity() instanceof ServerPlayer a && a != e.getEntity()) amount = of(a).outgoing(a, e.getEntity(), e.getSource(), amount);
        if (e.getEntity() instanceof ServerPlayer v) amount = of(v).incoming(v, e.getSource(), amount);
        if (amount <= 0F) e.setCanceled(true); else if (amount != e.getAmount()) e.setAmount(amount);
    }
    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof Player p && etherealms.races.race.SkillEffects.orcStance(p)) { e.setCanceled(true); return; }
        if (e.getEntity() instanceof Player p) e.setStrength(e.getStrength() * of(p).knockback());
    }
    /** Para empurrões das habilidades, que não passam pelo evento de knockback. */
    public static double pushScale(LivingEntity e) { return e instanceof Player p ? (etherealms.races.race.SkillEffects.orcStance(p) ? 0.0 : of(p).knockback()) : 1.0; }
    @SubscribeEvent
    public static void breakSpeed(PlayerEvent.BreakSpeed e) { e.setNewSpeed(e.getNewSpeed() * of(e.getEntity()).breakSpeed(e.getEntity())); }
    @SubscribeEvent
    public static void effectCheck(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof Player p && of(p).denies(e.getEffectInstance())) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
    public static void onSkill(ServerPlayer p) { of(p).onSkill(p); }
    private Traits() {}
}
