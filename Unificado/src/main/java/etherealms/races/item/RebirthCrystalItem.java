package etherealms.races.item;

import etherealms.races.data.ModData;
import etherealms.races.race.RaceCommands;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Cristal de Renascimento: consome 1 e faz o mesmo que "/raca resetar" (só raça e aparência; ficha e assinatura ficam). */
public class RebirthCrystalItem extends Item {
    public RebirthCrystalItem(Properties props) { super(props); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(st, level.isClientSide());
        if (!ModData.created(sp)) return InteractionResultHolder.fail(st);       // ainda sem personagem: não gasta
        RaceCommands.partialReset(sp);                                            // o cliente vê a raça vazia e abre a tela na etapa de raça
        level.playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1F, 1.4F);
        sp.displayClientMessage(Component.translatable("etherealms.item.rebirth.used"), true);
        if (!sp.getAbilities().instabuild) st.shrink(1);
        return InteractionResultHolder.sidedSuccess(st, false);
    }
    @Override public boolean isFoil(ItemStack s) { return true; }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("etherealms.item.rebirth.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(Component.translatable("etherealms.item.rebirth.tip2").withStyle(net.minecraft.ChatFormatting.DARK_PURPLE));
    }
}
