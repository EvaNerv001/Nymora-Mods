package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.entity.player.PlayerEnchantItemEvent;

/** Unicórnio: Afinidade Arcana, Conhecimento Erudito / Constituição Delicada, Dependência Arcana. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class UnicornTraits implements RacePassive {
    @Override public float outgoing(ServerPlayer p, LivingEntity t, DamageSource s, float a) { return Traits.arcane(s) ? a * 1.20F : a; }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) { return Traits.physical(s) ? a * 1.12F : a; }
    /** 3 habilidades em 30 s = exaustão arcana por 10 s. */
    @Override public void onSkill(ServerPlayer p) {
        var d = Traits.data(p);
        int casts = Traits.running(p, "casts_until") ? d.getInt("nym_casts") + 1 : 1;
        if (casts == 1) Traits.start(p, "casts_until", 600);
        if (casts >= 3) {
            Traits.effect(p, MobEffects.WEAKNESS, 200, 0);
            Traits.effect(p, MobEffects.DIG_SLOWDOWN, 200, 0);
            p.causeFoodExhaustion(6F);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("etherealms.trait.unicorn_tired"), true);
            casts = 0;
            d.remove("nym_casts_until");
        }
        d.putInt("nym_casts", casts);
    }
    @SubscribeEvent
    public static void enchant(PlayerEnchantItemEvent e) {                                    // estudar magia custa 1 nível a menos
        if (e.getEntity() instanceof ServerPlayer p && Traits.is(p, "unicorn")) p.giveExperienceLevels(1);
    }
}
