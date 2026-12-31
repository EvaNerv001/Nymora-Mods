package etherealms.races.client;

import etherealms.races.EtherealmsRaces;
import etherealms.races.client.render.RaceModels;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Comandos SÓ DO CLIENTE (não precisam de op e funcionam em qualquer mundo/servidor):
 *   /racas_modelos     mostra, por raça, se o modelo carregou, de onde veio e os avisos (pivô esquecido, UV fora, mesh ignorada...)
 *   /racas_recarregar  relê os .bbmodel/.png do disco AGORA (igual ao F3+T, sem recarregar o resto do jogo)
 */
@EventBusSubscriber(modid = EtherealmsRaces.ID, value = Dist.CLIENT)
public final class ClientCommands {
    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("racas_modelos").executes(c -> {
            for (Component line : RaceModels.report()) Minecraft.getInstance().gui.getChat().addMessage(line);
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("racas_recarregar").executes(c -> {
            RaceModels.reload();
            String error = reloadNaga();
            if (error != null) {
                Minecraft.getInstance().gui.getChat().addMessage(Component.literal(error));
                return 0;
            }
            Minecraft.getInstance().gui.getChat().addMessage(Component.literal("§a[Raças] Modelos e física da Naga recarregados. Veja o resultado com /racas_modelos"));
            return 1;
        }));
    }
    static String reloadNaga() {
        var file = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("config/nymora-naga.properties");
        try {
            etherealms.races.client.render.NagaTuning.reload(file);
            return null;
        } catch (java.io.IOException | IllegalArgumentException ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Naga: mantendo ajustes anteriores em {}", file, ex);
            return "§c[Naga] Mantidos os ajustes anteriores. "+ex.getMessage();
        }
    }

    private ClientCommands() {}
}
