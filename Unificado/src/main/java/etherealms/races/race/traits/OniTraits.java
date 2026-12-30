package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** Oni: Força Oni, Presença Intimidante / Desconfiança Social (preços, ver SocialTraits), Mobilidade Pesada. */
final class OniTraits implements RacePassive {
    @Override public void tick(ServerPlayer p) {
        Traits.add(p, Attributes.ATTACK_KNOCKBACK, "oni_force", 0.6);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "oni_heavy", -0.06);
        if (p.tickCount % 40 != 0) return;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(6), x -> x instanceof Enemy && x.getMaxHealth() <= 24F)) {   // criaturas menores
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, true));
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, true));
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.SMOKE, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 5, 0.2, 0.1, 0.2, 0.01);
        }
    }
    @Override public float outgoing(ServerPlayer p, LivingEntity t, DamageSource s, float a) { return Traits.melee(p, s) ? a * 1.15F : a; }
}
