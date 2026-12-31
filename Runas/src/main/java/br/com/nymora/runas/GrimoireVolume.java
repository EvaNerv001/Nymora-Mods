package br.com.nymora.runas;

import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Identidade editorial. A Travessia mantém o próprio fluxo de Study e o manuscrito oficial. */
public enum GrimoireVolume {
    TRAVESSIA("grimorio", "manuscrito.json", "ancestral", ""),
    PROFANO("grimoire_profane", "grimoires/profane.json", "demonic", "profane/");

    public final String item, manuscript, alphabet, skin;
    GrimoireVolume(String item,String manuscript,String alphabet,String skin) {
        this.item=item;
        this.manuscript=manuscript;
        this.alphabet=alphabet;
        this.skin=skin;
    }

    @FunctionalInterface
    public interface Reader {
        void open(GrimoireVolume volume,int pages,int restored);
    }
    private static Reader reader=(v,pages,restored)->{};
    public static void bind(Reader open){reader=open;}

    static void confirmed(int pages,int bit){
        if((bit==1||bit==2)&&(pages&bit)!=0)reader.open(PROFANO,pages,bit);
    }

    public static final class Leaf extends Item {
        final GrimoireVolume volume;
        final int bit;
        Leaf(GrimoireVolume volume,int bit){
            super(new Properties().stacksTo(1));
            this.volume=volume;
            this.bit=bit;
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            if(player instanceof ServerPlayer p)hint(p,"hint");
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
    }

    private static void hint(Player player,String key){
        player.displayClientMessage(Component.translatable("nymora_runas.folio."+key),true);
    }

    public static final class Book extends Item {
        private final GrimoireVolume volume;
        private final String key;
        Book(GrimoireVolume volume){
            super(new Properties().stacksTo(1));
            this.volume=volume;
            key="nymora_runas:"+volume.item+"/pages";
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            ItemStack book=player.getItemInHand(hand);
            int pages=book.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt(key);
            if(!player.isShiftKeyDown()){
                if(level.isClientSide)reader.open(volume,pages,0);
            }else if(player instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && book.is(this)){
                ItemStack other=p.getOffhandItem();
                if(hand!=InteractionHand.MAIN_HAND || book.getCount()!=1 || other.getCount()!=1 ||
                        !(other.getItem() instanceof Leaf leaf) || leaf.volume!=volume){
                    hint(p,"hint");
                }else if((pages & leaf.bit)!=0){
                    hint(p,"duplicate");
                }else{
                    CustomData.update(DataComponents.CUSTOM_DATA,book,tag->tag.putInt(key,pages|leaf.bit));
                    if(!p.getAbilities().instabuild)other.shrink(1);
                    PacketDistributor.sendToPlayer(p,new RuneNet.Restored(pages|leaf.bit,leaf.bit));
                }
            }
            return InteractionResultHolder.sidedSuccess(book,level.isClientSide);
        }
    }
}
