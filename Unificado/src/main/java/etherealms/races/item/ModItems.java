package etherealms.races.item;

import etherealms.races.EtherealmsRaces;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Itens do mod. Item novo: uma linha aqui + models/item/<id>.json + textures/item/<id>.png + lang item.etherealms_races.<id>. */
public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EtherealmsRaces.ID);
    /** Usar (botão direito) = renascer: apaga só a raça e reabre a escolha de raça + aparência. Receita em data/etherealms_races/recipe/. */
    public static final DeferredItem<RebirthCrystalItem> REBIRTH_CRYSTAL = ITEMS.registerItem("rebirth_crystal", RebirthCrystalItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> { if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(REBIRTH_CRYSTAL); });
    }
    private ModItems() {}
}
