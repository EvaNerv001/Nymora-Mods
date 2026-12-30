package etherealms.races.grimoire;

import etherealms.races.data.ModData;
import etherealms.races.network.GrimoirePacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public final class GrimoireItem extends Item {
    private final Grimoire book;

    public GrimoireItem(Properties properties, Grimoire book) {
        super(properties);
        this.book = book;
    }

    public static final class Leaf extends Item {
        private final Grimoire volume;
        private final Grimoire.Chapter chapter;

        public Leaf(Properties properties, Grimoire volume, int page) {
            super(properties);
            this.volume = volume;
            this.chapter = volume.chapters.stream().filter(c -> page > 0 && c.page() == page).findFirst().orElseThrow();
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p && allowed(p, volume)) {
                CompoundTag data = progress(p, volume);
                data.getCompound("pages").putBoolean(chapter.contract(), true);
                message(p, "hint");
            }
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }
    }

    private static void message(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("grimoire.etherealms_races." + key), true);
    }

    private static boolean allowed(ServerPlayer p, Grimoire volume) {
        if (!p.isAlive() || p.isSpectator()) return false;
        if (volume.race.equals(ModData.race(p))) return true;
        message(p, "denied");
        return false;
    }

    private static CompoundTag child(CompoundTag parent, String key) {
        if (!parent.contains(key, net.minecraft.nbt.Tag.TAG_COMPOUND)) parent.put(key, new CompoundTag());
        return parent.getCompound(key);
    }

    // Os registros futuros permanecem vazios até a integração das respectivas etapas.
    private static CompoundTag progress(ServerPlayer p, Grimoire volume) {
        CompoundTag kept = child(p.getPersistentData(), Player.PERSISTED_NBT_TAG);
        CompoundTag data = child(child(kept, "etherealms_races:grimoires"), volume.id);
        child(data, "pages");
        child(data, "contracts");
        child(data, "first_summons");
        child(data, "cinematics");
        return data;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p && stack.is(this) && allowed(p, book)) {
            CompoundTag data = progress(p, book);
            CompoundTag learned = data.getCompound("contracts");
            CompoundTag found = data.getCompound("pages");
            ItemStack other = p.getOffhandItem();
            if (p.isShiftKeyDown()) {
                if (hand != InteractionHand.MAIN_HAND || other.isEmpty()
                        || !(other.getItem() instanceof Leaf leaf) || leaf.volume != book) {
                    message(p, "hint");
                } else {
                    String key = leaf.chapter.contract();
                    found.putBoolean(key, true);
                    if (learned.getBoolean(key)) {
                        message(p, "duplicate");
                    } else {
                        learned.putBoolean(key, true);
                        if (!p.getAbilities().instabuild) other.shrink(1);
                        message(p, "inserted");
                    }
                }
            } else {
                int pages = 0, discoveries = 0;
                for (var c : book.chapters) {
                    if (c.page() == 0 || learned.getBoolean(c.contract())) pages |= 1 << c.page();
                    if (found.getBoolean(c.contract())) discoveries |= 1 << c.page();
                }
                PacketDistributor.sendToPlayer(p, new GrimoirePacket(book.id, pages, discoveries));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
