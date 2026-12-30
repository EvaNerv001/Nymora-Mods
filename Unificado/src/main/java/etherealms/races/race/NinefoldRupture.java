package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.network.NinefoldFxPacket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * SERVIDOR da Ruptura das Nove Caudas (Z da Kitsune).
 *   Z (1ª vez): concentração (1,2 s) → explosão de ignição → as 9 chamas ficam ARMADAS flutuando sobre as pontas (persistente: não precisa segurar Z).
 *   Z (2ª vez, armada): as 9 chamas são disparadas em leque → UMA explosão espiritual (8 de dano, raio 4, empurrão) → habilidade CONSUMIDA, chamas somem.
 *   Se ninguém dispara em ARMED_MAX (20 s) a habilidade expira e as chamas somem. Só voltam com nova ativação (a recarga de 30 s corre desde a ativação, em Skills.java).
 * O servidor é dono do estado, do tempo, do dano e do empurrão; o cliente só desenha (NinefoldFx). Quem passa a ver um jogador armado recebe o estado na hora.
 */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class NinefoldRupture {
    public static final int PREP = 24, FLIGHT = 10, ARMED_MAX = 400;
    public static final double RANGE = 10.0, RADIUS = 4.0;
    private static final float DAMAGE = 8F;
    private static final DustParticleOptions SPIRIT = new DustParticleOptions(new Vector3f(0.0F, 0.9F, 1.0F), 1.2F);
    private enum S { CHARGE, ARMED, FLYING }

    private static final class Cast {
        final ServerPlayer sp; final ServerLevel lv; final long t0; S st = S.CHARGE; long expire, fireAt; Vec3 impact;
        Cast(ServerPlayer sp) { this.sp = sp; this.lv = (ServerLevel) sp.level(); this.t0 = lv.getGameTime(); }
    }
    private static final Map<UUID, Cast> ACTIVE = new HashMap<>();

    /** Chamado a cada Z (SkillEffects.use) ANTES da recarga. true = tratado aqui (armada → dispara; ocupada → avisa). false = ativar normalmente. */
    public static boolean press(ServerPlayer sp) {
        Cast c = ACTIVE.get(sp.getUUID()); if (c == null) return false;
        if (c.st == S.ARMED) fire(c);
        else sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Ruptura em andamento"), true);
        return true;
    }

    /** Ativação (passa pela recarga normal). */
    public static boolean cast(ServerPlayer sp) {
        if (ACTIVE.containsKey(sp.getUUID())) return false;
        Cast c = new Cast(sp); ACTIVE.put(sp.getUUID(), c);
        send(sp, NinefoldFxPacket.START, PREP, sp.position());
        sound(c.lv, sp.position(), SoundEvents.BEACON_ACTIVATE, 0.7F, 1.9F);
        sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PREP + 2, 3, false, false, false));   // concentração: quase parado
        return true;
    }

    public static void tick() {
        if (ACTIVE.isEmpty()) return;
        for (Map.Entry<UUID, Cast> en : new ArrayList<>(ACTIVE.entrySet())) {
            Cast c = en.getValue(); ServerPlayer sp = c.sp; long now = c.lv.getGameTime();
            if (!sp.isAlive() || sp.hasDisconnected() || sp.level() != c.lv || sp.isSpectator()) { ACTIVE.remove(en.getKey()); send(sp, NinefoldFxPacket.CANCEL, 0, sp.position()); continue; }
            switch (c.st) {
                case CHARGE -> {
                    long age = now - c.t0;
                    if (age < PREP) { if (age % 2 == 0) orbit(c, age); }
                    else {                                                                              // explosão de ignição: as chamas acendem e ficam
                        c.st = S.ARMED; c.expire = now + ARMED_MAX;
                        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new NinefoldFxPacket(sp.getId(), NinefoldFxPacket.ARM, ARMED_MAX, 1, 0, 0));   // x = 1: acabou de acender (explosão de ignição)
                        c.lv.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.0, sp.getZ(), 26, 0.6, 0.6, 0.6, 0.18);
                        sound(c.lv, sp.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.3F, 1.5F);
                        sound(c.lv, sp.position(), SoundEvents.FIRECHARGE_USE, 0.8F, 1.7F);
                    }
                }
                case ARMED -> { if (now >= c.expire) { ACTIVE.remove(en.getKey()); send(sp, NinefoldFxPacket.CANCEL, 0, sp.position()); } }       // expirou sem disparar: consumida
                case FLYING -> { if (now >= c.fireAt + FLIGHT) { ACTIVE.remove(en.getKey()); explode(c); } }
            }
        }
    }

    private static void orbit(Cast c, long age) {                                                       // partículas espirituais convergindo para as caudas
        double r = 1.3 - 0.8 * age / PREP, y = 0.5 + age * 0.045;
        for (int k = 0; k < 3; k++) {
            double a = age * 0.5 + k * Math.PI * 2 / 3;
            c.lv.sendParticles(k == 0 ? ParticleTypes.END_ROD : SPIRIT, c.sp.getX() + Math.cos(a) * r, c.sp.getY() + y, c.sp.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    private static void fire(Cast c) {
        ServerPlayer sp = c.sp; c.st = S.FLYING; c.fireAt = c.lv.getGameTime();
        Vec3 eye = sp.getEyePosition(), look = sp.getLookAngle(), end = eye.add(look.scale(RANGE));
        var hit = c.lv.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        c.impact = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation().subtract(look.scale(0.4));   // parede: a explosão fica deste lado dela
        send(sp, NinefoldFxPacket.FIRE, FLIGHT, c.impact);
        sound(c.lv, sp.position(), SoundEvents.FIRECHARGE_USE, 1.0F, 1.6F);
        sound(c.lv, sp.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0F, 0.6F);
    }

    private static void explode(Cast c) {
        ServerPlayer sp = c.sp; Vec3 p = c.impact; ServerLevel lv = c.lv;
        send(sp, NinefoldFxPacket.IMPACT, 0, p);
        lv.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 36, 0.7, 0.5, 0.7, 0.26);
        lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 30, 1.4, 0.3, 1.4, 0.07);
        lv.sendParticles(SPIRIT, p.x, p.y, p.z, 36, 1.8, 0.6, 1.8, 0);
        sound(lv, p, SoundEvents.WARDEN_SONIC_BOOM, 0.7F, 1.7F);
        sound(lv, p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, 0.7F);
        // dano: UMA vez por alvo, só dentro do raio, só em quem a explosão "enxerga" (paredes protegem), nunca em você nem em aliados
        for (LivingEntity e : lv.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(RADIUS + 1.0))) {
            if (e == sp || !e.isAlive() || e.getBoundingBox().distanceToSqr(p) > RADIUS * RADIUS || !SkillEffects.canTarget(sp, e)) continue;
            if (lv.clip(new ClipContext(p, e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() != HitResult.Type.MISS) continue;
            etherealms.races.race.traits.Traits.skillDamage = true;                          // dano de habilidade (não conta como golpe corpo a corpo)
            try { e.hurt(sp.damageSources().playerAttack(sp), DAMAGE); }
            finally { etherealms.races.race.traits.Traits.skillDamage = false; }
            Vec3 d = e.position().subtract(p).multiply(1, 0, 1);
            d = (d.lengthSqr() < 1e-4 ? sp.getLookAngle().multiply(1, 0, 1) : d).normalize();
            e.push(d.x * 0.9, 0.35, d.z * 0.9); e.hurtMarked = true;                            // empurrão moderado
            lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 8, 0.25, 0.3, 0.25, 0.04);
        }
    }

    /** Quem começa a ver um jogador com as chamas armadas recebe o estado agora (sem explosão de ignição). */
    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (!(e.getTarget() instanceof ServerPlayer t) || !(e.getEntity() instanceof ServerPlayer w)) return;
        Cast c = ACTIVE.get(t.getUUID()); if (c == null || c.st != S.ARMED) return;
        PacketDistributor.sendToPlayer(w, new NinefoldFxPacket(t.getId(), NinefoldFxPacket.ARM, (int) Math.max(1, c.expire - c.lv.getGameTime()), 0, 0, 0));
    }

    private static void send(ServerPlayer sp, int phase, int ticks, Vec3 at) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new NinefoldFxPacket(sp.getId(), phase, ticks, at.x, at.y, at.z));
    }
    private static void sound(ServerLevel lv, Vec3 at, SoundEvent s, float vol, float pitch) { lv.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch); }

    public static boolean busy(UUID id) { return ACTIVE.containsKey(id); }
    /** Jogador saiu: cancela (o cliente volta ao normal). */
    public static void forget(UUID id) { Cast c = ACTIVE.remove(id); if (c != null) send(c.sp, NinefoldFxPacket.CANCEL, 0, c.sp.position()); }
    public static void clearAll() { ACTIVE.clear(); }
    private NinefoldRupture() {}
}
