package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import java.util.Set;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/** Humano: Conhecimento Tecnológico, Versatilidade / Sem Especialização (não ganha bônus de ambiente/combate), Dependência de Equipamentos. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class HumanTraits implements RacePassive {
    /** Só mecanismos que não podem ser desmontados de volta (sem duplicação infinita). */
    private static final Set<Item> TECH = Set.of(Items.PISTON, Items.STICKY_PISTON, Items.REPEATER, Items.COMPARATOR, Items.OBSERVER, Items.HOPPER,
        Items.DISPENSER, Items.DROPPER, Items.REDSTONE_LAMP, Items.REDSTONE_TORCH, Items.LEVER, Items.DAYLIGHT_DETECTOR, Items.NOTE_BLOCK, Items.TARGET);
    private static boolean bare(Player p) { return p.getArmorCoverPercentage() == 0F; }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) { return bare(p) && Traits.physical(s) ? a * 1.10F : a; }
    @Override public float outgoing(ServerPlayer p, LivingEntity t, DamageSource s, float a) { return Traits.melee(p, s) && p.getMainHandItem().isEmpty() ? a * 0.75F : a; }
    @Override public float breakSpeed(Player p) { return p.getMainHandItem().isEmpty() ? 0.8F : 1.05F; }   // sem ferramenta rende menos; com algo na mão, um pouco mais

    @SubscribeEvent
    public static void craft(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Traits.is(p, "human") || !TECH.contains(e.getCrafting().getItem())) return;
        if (p.getRandom().nextFloat() >= 0.20F) return;                                       // 20%: uma unidade extra
        ItemStack bonus = e.getCrafting().copyWithCount(1);
        if (!p.getInventory().add(bonus)) p.drop(bonus, false);
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("etherealms.trait.human_craft"), true);
    }
    @SubscribeEvent
    public static void xp(PlayerXpEvent.XpChange e) {                                         // Versatilidade: +10% de experiência ganha
        if (e.getAmount() <= 0 || !Traits.is(e.getEntity(), "human")) return;
        float v = e.getAmount() * 1.1F;
        int whole = (int) v;
        e.setAmount(whole + (e.getEntity().getRandom().nextFloat() < v - whole ? 1 : 0));
    }
}
