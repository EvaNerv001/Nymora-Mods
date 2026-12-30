package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Orc: Força Muscular, Estrutura Robusta / Agilidade Reduzida, Metabolismo Exigente. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class OrcTraits implements RacePassive {
    @Override public float outgoing(ServerPlayer p, LivingEntity t, DamageSource s, float a) {
        if (!Traits.melee(p, s)) return a;
        p.causeFoodExhaustion(0.3F);
        return a * 1.10F;
    }
    @Override public float breakSpeed(Player p) { return 1.20F; }
    @Override public float knockback() { return 0.5F; }
    @Override public void tick(ServerPlayer p) {
        Traits.add(p, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, "orc_sturdy", 0.4);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "orc_slow", -0.08);
        if (p.isSprinting() || p.isSwimming()) p.causeFoodExhaustion(0.25F);
    }
    @SubscribeEvent
    public static void mined(BlockEvent.BreakEvent e) { if (Traits.is(e.getPlayer(), "orc")) e.getPlayer().causeFoodExhaustion(0.02F); }
}
