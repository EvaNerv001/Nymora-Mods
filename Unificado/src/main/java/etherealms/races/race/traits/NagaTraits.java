package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForgeMod;

/** Nagá: Sentidos Serpentinos, Escamas Naturais, Adaptação Corporal / Sensibilidade ao Frio, Movimentação Especializada. */
final class NagaTraits implements RacePassive {
    @Override public void fast(ServerPlayer p) {
        // O servidor limita a tração sem enviar coordenadas de ossos por tick.
        float support=etherealms.races.race.NagaDrive.grounded(p)
            ? etherealms.races.race.NagaDrive.sample(p).support() : 1;
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "naga_support", support<.35f ? -.08 : support<.6f ? -.04 : 0);
    }

    @Override public void tick(ServerPlayer p) {
        Traits.add(p, Attributes.ARMOR, "naga_scales", 3);
        Traits.add(p, Attributes.STEP_HEIGHT, "naga_slither", 0.4);                           // desliza por cima de 1 bloco
        Traits.mul(p, NeoForgeMod.SWIM_SPEED, "naga_swim", 0.25);
        boolean cold = Traits.cold(p);
        Traits.status(p, "cold", cold);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "naga_cold", cold ? -0.18 : 0);
        var under = p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ()));
        boolean slippery = p.onGround() && (under.is(BlockTags.ICE) || under.is(Blocks.SNOW_BLOCK) || under.is(Blocks.SOUL_SAND));
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "naga_terrain", slippery ? -0.15 : 0);
        if (p.tickCount % 20 != 0) return;
        // vibrações: o que se mexe no chão ou na água até 14 blocos (jogador agachado não é percebido)
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(14), x -> x != p && x.isAlive() && !x.isSpectator())) {
            boolean moving = e.position().distanceToSqr(e.xOld, e.yOld, e.zOld) > 0.0004 || e.getDeltaMovement().horizontalDistanceSqr() > 0.002
                || (e instanceof Player o && o.isSprinting());
            if (moving && !e.isShiftKeyDown()) Traits.sense(p, ParticleTypes.SCULK_CHARGE_POP, e.getX(), e.getY() + 0.3, e.getZ());
        }
    }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) { return Traits.freezing(s) ? a * 1.5F : a; }
}
