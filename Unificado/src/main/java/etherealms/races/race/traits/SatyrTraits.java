package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;

/** Sátiro: Resistência ao Frio, Passos Montanheses, Sobrevivência em Altitude / Sensibilidade ao Calor, Regiões Áridas. */
final class SatyrTraits implements RacePassive {
    @Override public void fast(ServerPlayer p) { if (p.getTicksFrozen() > 0) p.setTicksFrozen(0); }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) { return Traits.freezing(s) ? 0F : a; }
    @Override public void tick(ServerPlayer p) {
        var under = p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ()));
        boolean rocky = p.blockPosition().getY() >= 90 || under.is(BlockTags.BASE_STONE_OVERWORLD) || under.is(Blocks.GRAVEL) || under.is(Blocks.COBBLESTONE);
        Traits.add(p, Attributes.STEP_HEIGHT, "satyr_climb", rocky ? 0.5 : 0);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "satyr_rock", rocky ? 0.10 : 0);
        Traits.add(p, Attributes.SAFE_FALL_DISTANCE, "satyr_hooves", rocky ? 3 : 0);
        boolean high = p.getY() >= 120 && p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD;
        Traits.status(p, "satyr_high", high);
        Traits.add(p, Attributes.JUMP_STRENGTH, "satyr_high_jump", high ? 0.07 : 0);
        if (high && p.tickCount % 80 == 0 && p.getFoodData().getFoodLevel() > 6) p.heal(1F);
        boolean hot = Traits.hot(p);
        Traits.status(p, "heat", hot);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "satyr_heat", hot ? -0.10 : 0);
        if (hot) p.causeFoodExhaustion(0.1F);
    }
    @Override public float breakSpeed(Player p) { return Traits.arid(p) ? 0.85F : 1F; }
}
