package etherealms.races.race.traits;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import etherealms.races.EtherealmsRaces;
import net.minecraft.server.level.ServerPlayer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Reação dos aldeões: Oni (Desconfiança) cobra +25%, Demônio (Rejeição) +35%. O jogo zera o ajuste ao fechar a troca, então não acumula. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class SocialTraits {
    private static final Map<UUID, Villager> TALKING = new HashMap<>();
    @SubscribeEvent
    public static void talk(PlayerInteractEvent.EntityInteract e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Villager v) TALKING.put(p.getUUID(), v);
    }
    @SubscribeEvent
    public static void open(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof MerchantMenu)) return;
        Villager v = TALKING.remove(p.getUUID());
        float extra = Traits.is(p, "oni") ? 0.25F : Traits.is(p, "demon") ? 0.35F : 0F;
        if (v == null || extra == 0F || v.getTradingPlayer() != p) return;
        for (MerchantOffer o : v.getOffers()) o.addToSpecialPriceDiff(Math.max(1, Math.round(o.getBaseCostA().getCount() * extra)));
        p.displayClientMessage(Component.translatable("etherealms.trait.social"), true);
    }
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent e) { TALKING.remove(e.getEntity().getUUID()); }
}
