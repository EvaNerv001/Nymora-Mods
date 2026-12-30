package etherealms.races.client;

import com.mojang.blaze3d.platform.InputConstants;
import etherealms.races.network.ImpInteractPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tecla (V) que abre a RODA de criaturas interativas (PetWheelScreen); antes só interagia com o diabrete (padrão V, configurável em Controles > Etherealms). Cada toque faz a próxima interação. */
public final class ImpKey {
    private static final KeyMapping KEY = new KeyMapping("key.etherealms_races.imp_interact", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME,
        net.neoforged.neoforge.client.settings.KeyModifier.NONE, InputConstants.Type.KEYSYM, InputConstants.KEY_V, "key.categories.etherealms");
    public static boolean matches(int key, int scan) { return KEY.matches(key, scan); }
    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            boolean press = false; while (KEY.consumeClick()) press = true;                    // vários cliques no mesmo tick contam como UM
            if (press && mc.player != null && mc.screen == null) {
                // só abre se existir ALGUMA criatura interativa disponível (pet spawnado): raças sem pet não abrem menu nenhum
                net.minecraft.world.entity.player.Player me = mc.player;
                if (etherealms.races.pet.Pets.all().stream().anyMatch(x -> x.available().test(me))) mc.setScreen(new PetWheelScreen());
            }
        });
    }
    private ImpKey() {}
}
