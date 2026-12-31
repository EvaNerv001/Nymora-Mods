package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageTypes;

/** Draconato: Sangue Vulcânico (80% menos dano de fogo e lava), Constituição Dracônica / Sensibilidade ao Frio, Estrutura Imponente. (Soma com a Cristalização, que age depois.) */
final class DraconianTraits implements RacePassive {
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) {
        if (Traits.fire(s)) return a * 0.2F;   // resistente a fogo: fogo, lava, magma e bolas de fogo causam só 20% do dano
        if (Traits.freezing(s)) return a * 1.5F;
        if (s.is(DamageTypes.FALL) || s.is(DamageTypes.EXPLOSION) || s.is(DamageTypes.PLAYER_EXPLOSION) || s.is(DamageTypes.FLY_INTO_WALL)) return a * 0.75F;   // impactos
        return Traits.physical(s) ? a * 0.92F : a;
    }
    @Override public void fast(ServerPlayer p) {
        if (p.getRemainingFireTicks() > 0) p.clearFire();   // nunca fica pegando fogo
    }
    @Override public void tick(ServerPlayer p) {
        if (p.getRemainingFireTicks() > 10 && !p.isInLava()) p.setRemainingFireTicks(p.getRemainingFireTicks() - 10);   // apaga 2x mais rápido
        boolean cold = Traits.cold(p);
        Traits.status(p, "cold", cold);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "dragon_cold", cold ? -0.12 : 0);
        Traits.mul(p, Attributes.ATTACK_DAMAGE, "dragon_cold_hit", cold ? -0.10 : 0);
        // apertado = teto baixo + paredes em pelo menos 2 lados
        var head = p.blockPosition().above();
        int walls = 0;
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) if (Traits.solid(p, head.relative(d))) walls++;
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "dragon_tight", Traits.lowCeiling(p) && walls >= 2 ? -0.15 : 0);
    }
}
