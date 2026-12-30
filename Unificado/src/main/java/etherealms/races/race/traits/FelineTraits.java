package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Felino: Conhecimento Agrícola, Agilidade Felina / Constituição Leve, Dependência de Alimentação. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class FelineTraits implements RacePassive {
    @Override public void tick(ServerPlayer p) {
        Traits.mul(p, Attributes.MOVEMENT_SPEED, "feline_agile", 0.12);
        Traits.add(p, Attributes.JUMP_STRENGTH, "feline_leap", 0.07);
        Traits.add(p, Attributes.SAFE_FALL_DISTANCE, "feline_land", 3);
        p.causeFoodExhaustion(0.02F);                                                        // 1 ponto de fome a mais a cada ~100 s
    }
    @Override public float knockback() { return 1.35F; }
    @SubscribeEvent
    public static void harvest(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !Traits.is(p, "feline") || p.isCreative() || !(e.getLevel() instanceof ServerLevel lv)) return;
        if (!(e.getState().getBlock() instanceof CropBlock crop) || !crop.isMaxAge(e.getState()) || p.getRandom().nextFloat() >= 0.5F) return;
        var drops = Block.getDrops(e.getState(), lv, e.getPos(), null, p, p.getMainHandItem());
        if (!drops.isEmpty()) { ItemStack extra = drops.get(0).copyWithCount(1); Block.popResource(lv, e.getPos(), extra); }
    }
    @SubscribeEvent
    public static void trample(BlockEvent.FarmlandTrampleEvent e) { if (Traits.is(e.getEntity(), "feline")) e.setCanceled(true); }
}
