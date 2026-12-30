package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;

/** Fada: Asas Naturais, Sensibilidade Mágica / Consumo Mágico Elevado, Fragilidade Física. */
final class FairyTraits implements RacePassive {
    @Override public void fast(ServerPlayer p) {                                              // planar: agache para cair normal
        if (p.onGround() || p.isShiftKeyDown() || p.fallDistance < 2.5F || p.isFallFlying() || p.isInWater()) return;
        MobEffectInstance c = p.getEffect(MobEffects.SLOW_FALLING);
        if (c == null || c.getDuration() < 5) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, true, false, false));
    }
    @Override public void tick(ServerPlayer p) {
        Traits.add(p, Attributes.SAFE_FALL_DISTANCE, "fairy_wings", 3);
        if (p.tickCount % 60 != 0) return;
        for (BlockPos pos : Traits.scan(p, 10, 12, s -> s.is(Blocks.ENCHANTING_TABLE) || s.is(Blocks.AMETHYST_CLUSTER) || s.is(Blocks.BUDDING_AMETHYST)
                || s.is(Blocks.BEACON) || s.is(Blocks.BREWING_STAND) || s.is(Blocks.END_PORTAL_FRAME) || s.is(Blocks.RESPAWN_ANCHOR) || s.is(Blocks.CONDUIT)))
            Traits.sense(p, ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
    }
    @Override public void onSkill(ServerPlayer p) { p.causeFoodExhaustion(6F); }              // 1,5 ponto de fome por habilidade
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) { return Traits.physical(s) ? a * 1.20F : a; }
}
