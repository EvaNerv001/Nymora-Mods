package br.com.nymora.runas;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.common.NeoForge;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Holder;
import net.minecraft.world.level.material.PushReaction;

@Mod(Runas.ID)
public final class Runas {
    public static final String ID="nymora_runas";
    public static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
    public static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    public static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    public static final Supplier<CircleBlock> CIRCLE=BLOCKS.register("ritual",()->new CircleBlock(BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(0.3f).pushReaction(PushReaction.BLOCK).noLootTable()));
    public static final Supplier<BlockEntityType<CircleEntity>> CIRCLE_ENTITY=ENTITIES.register("ritual",()->BlockEntityType.Builder.of(CircleEntity::new,CIRCLE.get()).build(null));
    public static final Supplier<Item> CHISEL=ITEMS.register("cinzel",()->new RitualItem(new Item.Properties().stacksTo(1),false));
    public static final Supplier<Item> NECKLACE=ITEMS.register("permanence_necklace",Permanence::new);
    public static final Supplier<Item> MARKER=ITEMS.register("vinculo",()->new RitualItem(new Item.Properties().stacksTo(1),true));
    public static final Supplier<Item> BOOK=ITEMS.register("grimorio",()->new Item(new Item.Properties().stacksTo(1)){
        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){
            if(player instanceof net.minecraft.server.level.ServerPlayer p)Study.open(p);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
    });
    public static final Supplier<Item> PROFANE=ITEMS.register(GrimoireVolume.PROFANO.item,()->new GrimoireVolume.Book(GrimoireVolume.PROFANO));
    public static final Supplier<Item> ARCANE_PAGE=ITEMS.register("page_arcane",()->new GrimoireVolume.Leaf(GrimoireVolume.PROFANO,1));
    public static final Supplier<Item> ABYSSAL_PAGE=ITEMS.register("page_abyssal",()->new GrimoireVolume.Leaf(GrimoireVolume.PROFANO,2));
    static {
        TABS.register("runas",()->CreativeModeTab.builder().title(Component.literal("Nymora | Runas")).icon(()->new ItemStack(CHISEL.get())).displayItems((p,o)->{o.accept(BOOK.get());o.accept(CHISEL.get());o.accept(MARKER.get());o.accept(NECKLACE.get());o.accept(PROFANE.get());o.accept(ARCANE_PAGE.get());o.accept(ABYSSAL_PAGE.get());}).build());
    }
    public Runas(IEventBus bus,net.neoforged.fml.ModContainer container){
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER,RiteTiming.SPEC,"nymora-rituais.toml");
        Chime.register(bus); BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); TABS.register(bus);
        bus.addListener(RuneNet::register);
        Distortion.register();
        NeoForge.EVENT_BUS.addListener(Travel::tick);
        NeoForge.EVENT_BUS.addListener(Travel::logout);
        NeoForge.EVENT_BUS.addListener(Travel::stopped);
        NeoForge.EVENT_BUS.addListener(Destinations::clonePlayer);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)RuneNet.syncAnchors(p);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent e)->{
            if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)RuneNet.syncAnchors(p);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e)->{
            if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)RuneNet.syncAnchors(p);
        });
        NeoForge.EVENT_BUS.addListener(Study::clonePlayer);
        NeoForge.EVENT_BUS.addListener(Travel::commands);
    }
}
