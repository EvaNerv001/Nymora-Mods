package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Witch;

/** Kitsune: Herança Espiritual, Instinto Sobrenatural / Legado Incompleto, Constituição Delicada. */
final class KitsuneTraits implements RacePassive {
    @Override public void tick(ServerPlayer p) {
        if (p.tickCount % 40 != 0) return;
        var found = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(20), e -> e != p && e.isAlive()
            && (e.getType().is(EntityTypeTags.UNDEAD) || e instanceof Witch || e instanceof Vex || e instanceof Evoker || e instanceof EnderMan));
        for (LivingEntity e : found) Traits.sense(p, ParticleTypes.SOUL_FIRE_FLAME, e.getX(), e.getY() + e.getBbHeight() + 0.4, e.getZ());
        if (!found.isEmpty() && !Traits.data(p).getBoolean("nym_felt")) p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.6F);
        Traits.data(p).putBoolean("nym_felt", !found.isEmpty());
    }
    /** +15% em magia/habilidades; depois de usar uma habilidade o fragmento se esgota por 20 s (-10%). */
    @Override public float outgoing(ServerPlayer p, LivingEntity t, DamageSource s, float a) {
        if (!Traits.arcane(s)) return a;
        return a * (Traits.running(p, "spent") ? 0.90F : 1.15F);
    }
    /** O dano da própria habilidade que esgota o legado ainda sai com bônus (o esgotamento começa 3 s depois). */
    @Override public void onSkill(ServerPlayer p) { if (!Traits.running(p, "spent") && !Traits.running(p, "pending")) { Traits.start(p, "pending", 60); Traits.data(p).putBoolean("nym_due", true); } }
    @Override public void fast(ServerPlayer p) {
        if (Traits.data(p).getBoolean("nym_due") && !Traits.running(p, "pending")) { Traits.data(p).putBoolean("nym_due", false); Traits.start(p, "spent", 400); }
        Traits.status(p, "kitsune_spent", Traits.running(p, "spent"));
    }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) { return Traits.physical(s) ? a * 1.12F : a; }
}
