package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/** Slime: Corpo Maleável, Elasticidade / Vulnerabilidade ao Calor, Incompatibilidade de Equipamentos. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class SlimeTraits implements RacePassive {
    @Override public void tick(ServerPlayer p) {
        Traits.add(p, Attributes.JUMP_STRENGTH, "slime_elastic", 0.18);
        Traits.add(p, Attributes.SAFE_FALL_DISTANCE, "slime_elastic_fall", 2);
        Traits.mul(p, Attributes.ARMOR, "slime_loose_armor", p.getArmorCoverPercentage() > 0F ? -0.30 : 0);
        boolean hot = Traits.hot(p);
        Traits.status(p, "heat", hot);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "slime_heat", hot ? -0.12 : 0);
        if (hot) p.causeFoodExhaustion(0.1F);
    }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) {
        if (Traits.fire(s)) return a * 1.5F;
        return s.is(DamageTypes.FLY_INTO_WALL) || s.is(DamageTypes.FALLING_BLOCK) ? a * 0.5F : a;
    }
    @SubscribeEvent
    public static void fall(LivingFallEvent e) { if (Traits.is(e.getEntity(), "slime")) e.setDamageMultiplier(e.getDamageMultiplier() * 0.3F); }
}
