package etherealms.races.client;
import etherealms.races.EtherealmsRaces;
import etherealms.races.client.screen.RealmCreateScreen;
import etherealms.races.data.ModData;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Abre a tela de criação sozinha enquanto o jogador ainda não criou o personagem (espera 0,5 s depois de entrar, para o servidor sincronizar). */
@EventBusSubscriber(modid = EtherealmsRaces.ID, value = Dist.CLIENT)
public final class ScreenOpener {
    private static int wait;
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || ModData.created(mc.player)) { wait = 0; return; }
        if (mc.screen != null || mc.player.isDeadOrDying()) return;
        if (++wait >= 10) { wait = 0; mc.setScreen(new RealmCreateScreen()); }
    }
    private ScreenOpener() {}
}
