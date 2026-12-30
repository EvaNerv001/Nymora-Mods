package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.entity.HellChainsEntity;
import etherealms.races.entity.ModEntities;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import org.joml.Vector3f;

/**
 * SERVIDOR das Correntes do Inferno (Z do Demônio): dono da duração, da imobilização, do dano e da soltura.
 * Um alvo preso por vez para cada jogador. Os modificadores são TEMPORÁRIOS (não vão para o save).
 * Números para balancear: RANGE e DAMAGE aqui, HOLD em HellChainsEntity, recarga em Skills.java.
 */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class HellChains {
    public static final double RANGE = 10.0;
    private static final float DAMAGE = 3F;
    /** Id dos modificadores; o cliente também usa para não dar "zoom" na câmera de quem está preso. */
    public static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "hell_chains_bind");
    private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(0.95F, 0.09F, 0.05F), 1.0F);

    private static final class Bind {
        final LivingEntity target; final ServerPlayer caster; final ServerLevel level; final HellChainsEntity fx; final long born;
        Vec3 anchor; boolean held, flyer;
        Bind(ServerPlayer caster, LivingEntity target, HellChainsEntity fx) {
            this.caster = caster; this.target = target; this.fx = fx; this.level = (ServerLevel) target.level(); this.born = level.getGameTime();
        }
    }
    private static final Map<UUID, Bind> BY_TARGET = new HashMap<>();

    /** O jogador já tem correntes ativas? */
    public static boolean busy(UUID caster) { return BY_TARGET.values().stream().anyMatch(b -> b.caster.getUUID().equals(caster)); }
    public static boolean owns(HellChainsEntity fx) { return BY_TARGET.values().stream().anyMatch(b -> b.fx == fx); }

    /** Regras extras (além do "alvo válido" geral do mod). */
    static boolean canBind(ServerPlayer sp, LivingEntity t) {
        if (BY_TARGET.containsKey(t.getUUID())) return false;
        if (t instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (t instanceof EnderDragon || t instanceof WitherBoss) return false;          // chefes não são presos
        if (t.getBbWidth() > 3F || t.getBbHeight() > 4.5F) return false;                 // grande demais para o modelo
        if (!sp.hasLineOfSight(t)) return false;
        Vec3 from = t.position().add(0, 0.2, 0);                                         // precisa de chão para as correntes saírem
        return sp.level().clip(new ClipContext(from, from.add(0, -4.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t)).getType() != HitResult.Type.MISS;
    }

    static boolean bind(ServerPlayer sp, LivingEntity t) {
        ServerLevel lv = (ServerLevel) sp.level();
        HellChainsEntity fx = ModEntities.HELL_CHAINS.get().create(lv);
        if (fx == null) return false;
        fx.moveTo(t.getX(), t.getY(), t.getZ(), t.yBodyRot, 0F);
        fx.start(t);
        BY_TARGET.put(t.getUUID(), new Bind(sp, t, fx));
        if (!lv.addFreshEntity(fx)) { BY_TARGET.remove(t.getUUID()); return false; }
        double yaw = Math.toRadians(t.yBodyRot);
        for (int k = 0; k < 4; k++) {                                                    // poeira onde cada corrente sai do chão
            double a = Math.PI / 4 + k * Math.PI / 2, lx = Math.cos(a) * 1.31, lz = Math.sin(a) * 1.31;
            double x = t.getX() + lx * Math.cos(yaw) - lz * Math.sin(yaw), z = t.getZ() + lx * Math.sin(yaw) + lz * Math.cos(yaw);
            lv.sendParticles(ParticleTypes.SMOKE, x, t.getY() + 0.1, z, 6, 0.15, 0.05, 0.15, 0.01);
            lv.sendParticles(EMBER, x, t.getY() + 0.15, z, 8, 0.2, 0.1, 0.2, 0);
        }
        lv.playSound(null, t.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.4F, 0.5F);
        lv.playSound(null, t.blockPosition(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.PLAYERS, 0.6F, 0.7F);
        return true;
    }

    /** Todo tick do servidor (RacePowers), depois que as entidades já se mexeram. */
    public static void tick() {
        if (BY_TARGET.isEmpty()) return;
        for (Map.Entry<UUID, Bind> en : new ArrayList<>(BY_TARGET.entrySet())) {
            Bind b = en.getValue();
            LivingEntity t = b.target;
            long age = b.level.getGameTime() - b.born;
            boolean over = b.fx.isRemoved() || b.fx.broken() || t.isRemoved() || !t.isAlive() || t.level() != b.level || t.isSpectator() || age >= HellChainsEntity.BREAK_AT;
            if (!over && age >= HellChainsEntity.CAPTURE_AT && !b.held) over = !capture(b);
            if (over) { BY_TARGET.remove(en.getKey()); release(b); continue; }
            if (b.held) hold(b, age);
            b.fx.setPos(t.getX(), t.getY(), t.getZ());                                   // as correntes acompanham o alvo
        }
    }

    private static boolean capture(Bind b) {
        LivingEntity t = b.target;
        if (b.caster.hasDisconnected() || !SkillEffects.canTarget(b.caster, t)) return false;   // virou aliado, PvP desligado...
        b.held = true;
        b.anchor = t.position();
        b.flyer = t.isNoGravity() || t instanceof FlyingMob || t instanceof FlyingAnimal || t instanceof Vex || t instanceof Blaze || t instanceof Bat || t instanceof Allay;
        t.stopRiding();
        modify(t, Attributes.MOVEMENT_SPEED, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(t, Attributes.FLYING_SPEED, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(t, Attributes.JUMP_STRENGTH, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(t, Attributes.KNOCKBACK_RESISTANCE, 1.0, AttributeModifier.Operation.ADD_VALUE);
        t.invulnerableTime = 0;
        etherealms.races.race.traits.Traits.skillDamage = true;                          // dano de habilidade (não conta como golpe corpo a corpo)
        try { t.hurt(b.caster.damageSources().playerAttack(b.caster), DAMAGE); }
        finally { etherealms.races.race.traits.Traits.skillDamage = false; }
        b.level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 14, 0.4, 0.5, 0.4, 0.15);
        b.level.playSound(null, t.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.6F, 0.7F);
        b.level.playSound(null, t.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 0.6F);
        return true;
    }

    private static void hold(Bind b, long age) {
        LivingEntity t = b.target;
        if (t.isPassenger()) t.stopRiding();
        if (t.isFallFlying() && t instanceof Player p) p.stopFallFlying();
        double dx = t.getX() - b.anchor.x, dz = t.getZ() - b.anchor.z, off = dx * dx + dz * dz;
        if (off > 16.0 || (b.flyer && Math.abs(t.getY() - b.anchor.y) > 4.0)) b.anchor = t.position();   // movido de fora (/tp): as correntes vão junto
        else if (t instanceof ServerPlayer p) {
            // o jogador controla a própria posição: só corrige se ele escorregar (pulo, impulso, dash); a câmera não gira
            if (off > 0.09 || p.getY() - b.anchor.y > 1.0)
                p.connection.teleport(b.anchor.x, Math.min(p.getY(), b.anchor.y + 1.0), b.anchor.z, p.getYRot(), p.getXRot(), EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
        } else {
            t.setPos(b.anchor.x, b.flyer ? b.anchor.y : t.getY(), b.anchor.z);
            t.setDeltaMovement(0, b.flyer ? 0 : Math.min(0, t.getDeltaMovement().y), 0);   // a gravidade continua valendo
            if (t instanceof Mob m) m.getNavigation().stop();
        }
        t.setSprinting(false);
        if (age % 4 == 0) b.level.sendParticles(EMBER, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 3, t.getBbWidth() * 0.6, t.getBbHeight() * 0.3, t.getBbWidth() * 0.6, 0);
    }

    /** Solta o alvo e rompe as correntes (seguro chamar em qualquer situação). */
    private static void release(Bind b) {
        LivingEntity t = b.target;
        unmodify(t, Attributes.MOVEMENT_SPEED);
        unmodify(t, Attributes.FLYING_SPEED);
        unmodify(t, Attributes.JUMP_STRENGTH);
        unmodify(t, Attributes.KNOCKBACK_RESISTANCE);
        HellChainsEntity fx = b.fx;
        if (fx.isRemoved() || !fx.shatter()) return;
        double y = fx.getY() + t.getBbHeight() * 0.5, w = t.getBbWidth() * 0.6;
        b.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHERITE_BLOCK.defaultBlockState()), fx.getX(), y, fx.getZ(), 28, w, 0.5, w, 0.12);
        b.level.sendParticles(EMBER, fx.getX(), y, fx.getZ(), 30, w, 0.6, w, 0);
        b.level.sendParticles(ParticleTypes.LARGE_SMOKE, fx.getX(), y, fx.getZ(), 14, w, 0.4, w, 0.02);
        b.level.playSound(null, fx.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.6F, 0.6F);
    }

    private static void modify(LivingEntity t, Holder<Attribute> attr, double amount, AttributeModifier.Operation op) {
        AttributeInstance i = t.getAttribute(attr);
        if (i == null) return;
        i.removeModifier(MODIFIER);
        i.addTransientModifier(new AttributeModifier(MODIFIER, amount, op));
    }
    private static void unmodify(LivingEntity t, Holder<Attribute> attr) {
        AttributeInstance i = t.getAttribute(attr);
        if (i != null) i.removeModifier(MODIFIER);
    }

    /** Jogador saiu do servidor (como alvo ou como quem lançou). */
    public static void forget(UUID id) {
        for (Map.Entry<UUID, Bind> en : new ArrayList<>(BY_TARGET.entrySet()))
            if (en.getKey().equals(id) || en.getValue().caster.getUUID().equals(id)) { BY_TARGET.remove(en.getKey()); release(en.getValue()); }
    }
    public static void clearAll() { BY_TARGET.clear(); }

    // Preso não escapa teleportando (enderman, shulker, pérola, fruta do coro).
    private static boolean held(Entity e) { Bind b = BY_TARGET.get(e.getUUID()); return b != null && b.held && b.target == e; }
    @SubscribeEvent public static void enderTeleport(EntityTeleportEvent.EnderEntity e) { if (held(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void pearl(EntityTeleportEvent.EnderPearl e) { if (held(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void chorus(EntityTeleportEvent.ChorusFruit e) { if (held(e.getEntity())) e.setCanceled(true); }

    // Preso nas correntes NÃO bate: jogador não consegue atacar e os golpes corpo a corpo de quem está preso (mob ou jogador) não causam dano nem efeitos.
    @SubscribeEvent public static void noPlayerAttack(AttackEntityEvent e) { if (held(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void noMeleeDamage(LivingIncomingDamageEvent e) {
        Entity src = e.getSource().getDirectEntity();                                   // direto = quem bateu (projétil/feitiço não entra)
        if (src != null && src == e.getSource().getEntity() && held(src)) e.setCanceled(true);
    }

    private HellChains() {}
}
