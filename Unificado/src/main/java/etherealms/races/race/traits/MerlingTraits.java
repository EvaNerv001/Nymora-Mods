package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.monster.Guardian;
import etherealms.races.race.SkillEffects;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

/** Tritão: Adaptação Aquática, Visão Submarina, Conhecimento Marinho / Dependência Aquática, Adaptação Terrestre Limitada. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class MerlingTraits implements RacePassive {
    private static final int DRY_1 = 6000, DRY_2 = 12000;                                     // 5 e 10 minutos seco
    @Override public void tick(ServerPlayer p) {
        boolean under = p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER);
        if (under) p.setAirSupply(p.getMaxAirSupply());                                       // guelras
        Traits.nightSight(p, under);
        boolean wet = p.isInWaterRainOrBubble() || SkillEffects.hydrated(p)
            || p.level().getBlockState(p.blockPosition()).is(net.minecraft.world.level.block.Blocks.WATER_CAULDRON);
        int dry = wet || p.isCreative() ? 0 : Math.min(DRY_2, Traits.data(p).getInt("nym_dry") + 10);
        Traits.data(p).putInt("nym_dry", dry);
        Traits.status(p, "merling_dry", dry >= DRY_1);
        Traits.status(p, "merling_parched", dry >= DRY_2);
        if (dry >= DRY_2) Traits.effect(p, MobEffects.WEAKNESS, 40, 0);
        boolean healthy = dry < DRY_1;                                                        // ressecado perde a vantagem na água
        Traits.add(p, Attributes.WATER_MOVEMENT_EFFICIENCY, "merling_fins", healthy ? 0.6 : 0);
        Traits.mul(p, NeoForgeMod.SWIM_SPEED, "merling_swim", healthy ? 0.4 : 0);
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "merling_land", p.isInWater() ? 0 : dry >= DRY_2 ? -0.18 : dry >= DRY_1 ? -0.12 : -0.06);
        if (p.isInWater() && p.tickCount % 40 == 0)
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24), x -> x instanceof WaterAnimal || x instanceof Guardian))
                Traits.sense(p, ParticleTypes.GLOW, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ());
    }
    @SubscribeEvent
    public static void fish(ItemFishedEvent e) {                                              // 35%: um peixe a mais
        Player p = e.getEntity();
        if (p.level().isClientSide || !Traits.is(p, "merling") || p.getRandom().nextFloat() >= 0.35F) return;
        ItemStack fish = new ItemStack(p.getRandom().nextBoolean() ? Items.COD : Items.SALMON);
        p.level().addFreshEntity(new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), fish));
    }
}
