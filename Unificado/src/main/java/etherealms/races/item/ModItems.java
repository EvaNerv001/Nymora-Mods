package etherealms.races.item;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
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

    public static final DeferredItem<Item> ARCANE_LUTE = ITEMS.registerItem("arcane_lute", properties -> new Item(properties) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!isBard(player) || player.isSpectator()) return InteractionResultHolder.fail(stack);
            if (player instanceof net.minecraft.server.level.ServerPlayer bard && etherealms.races.network.BardPacket.available(bard))
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(bard,
                        new etherealms.races.network.LutePacket(player.getId(), 0));
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
    },
            new Item.Properties().stacksTo(1));

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ModItems::syncLute);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start e) -> {
                    if (e.getEntity() instanceof Player player && player.isHolding(ARCANE_LUTE.get())
                            && isBard(player) && !e.getItem().is(ARCANE_LUTE.get())) e.setCanceled(true);
                });
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> { if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(REBIRTH_CRYSTAL); });
    }

    private static void syncLute(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) return;
        if (player.isHolding(ARCANE_LUTE.get()) && player.isUsingItem() && isBard(player)
                && !player.getUseItem().is(ARCANE_LUTE.get())) player.stopUsingItem();
        etherealms.races.network.BardPacket.tick(player);
        long previous = player.hasData(ModData.LUTE_POSE) ? player.getData(ModData.LUTE_POSE) : 0;
        long next = 0;
        if (player.isAlive() && !player.isSpectator() && isBard(player)) {
            boolean held = player.isHolding(ARCANE_LUTE.get());
            if (held || ownsLute(player)) {
                if (previous != 0 && held == (previous > 0)) return;
                long now = clock(player);
                long elapsed = previous == 0 ? (held ? DRAW_TICKS : 0)
                        : Math.clamp(now - Math.abs(previous), 0, DRAW_TICKS);
                // Mirror elapsed time when changing direction mid-draw.
                next = (held ? 1 : -1) * (now - (DRAW_TICKS - elapsed));
            }
        }
        if (next != previous) player.setData(ModData.LUTE_POSE, next);
    }

    public static final int DRAW_TICKS = 16;
    // Sign indicates direction. Zero is reserved for no instrument.
    public static long clock(Player player) { return player.level().getGameTime() + DRAW_TICKS + 1; }

    public static boolean isBard(Player player) {
        return player.hasData(ModData.PROFILE) && "bard".equals(player.getData(ModData.PROFILE).job());
    }

    private static boolean ownsLute(Player player) {
        for (var stack : player.getInventory().items) if (stack.is(ARCANE_LUTE.get())) return true;
        return player.isHolding(ARCANE_LUTE.get());
    }

    public static void grantBardLute(net.minecraft.server.level.ServerPlayer player) {
        if (isBard(player) && !ownsLute(player))
            net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(player, ARCANE_LUTE.get().getDefaultInstance());
    }

    private ModItems() {}
}
