package etherealms.races.entity;

import etherealms.races.EtherealmsRaces;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Compatibilidade com os fragmentos do Grimório Profano de Runas 0.6.0. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class ProfaneContracts {
    static final ResourceLocation BOOK = ResourceLocation.fromNamespaceAndPath("nymora_runas", "grimoire_profane");
    private static final String PAGES = BOOK + "/pages";
    private static final int CONTRACTS = 1 | 2; // Arcano (Cute), Abissal (Shadow)

    static boolean installed() {
        return ModList.get().isLoaded(BOOK.getNamespace());
    }

    static int known(ServerPlayer player) {
        if (!installed()) return 0;
        // Preserva também o conhecimento registrado por versões com progressão no jogador.
        int previous = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getInt("nymora_runas:profane_knowledge");
        return (previous | ImpProgress.read(player).getInt("profanePages")) & CONTRACTS;
    }

    static int pages(ItemStack book) {
        return book.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(PAGES) & CONTRACTS;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBook(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) return;
        ItemStack book = event.getItemStack();
        if (!BOOK.equals(BuiltInRegistries.ITEM.getKey(book.getItem())) || !installed()) return;

        int before = pages(book);
        boolean restoring = player.isShiftKeyDown();
        // O evento precede Item.use. Runas grava a restauração na mesma pilha durante o uso.
        player.server.tell(new TickTask(player.server.getTickCount(), () -> {
            if (event.isCanceled() || player.isRemoved() || !player.isAlive() || player.isSpectator()) return;
            int learned = restoring ? pages(book) : before;
            if (restoring && (learned & ~before) == 0) return;
            if (learned != 0) ImpProgress.learnContracts(player, learned);
        }));
    }

    private ProfaneContracts() {}
}
