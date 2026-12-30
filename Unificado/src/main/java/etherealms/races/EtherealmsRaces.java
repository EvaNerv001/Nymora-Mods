package etherealms.races;

import etherealms.races.client.ClientInit;
import etherealms.races.data.ModData;
import etherealms.races.network.ModNetwork;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

/** Entrada do mod de RAÇAS: só registra as coisas. Poderes e comandos se registram sozinhos (@EventBusSubscriber). Não depende de nenhum outro mod. */
@Mod(EtherealmsRaces.ID)
public class EtherealmsRaces {
    public static final String ID = "etherealms_races";

    public EtherealmsRaces(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, etherealms.races.race.CrystalConfig.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, etherealms.races.client.screen.MenuTheme.SPEC);
        ModData.register(modBus);
        etherealms.races.entity.ModEntities.register(modBus);             // portal e criatura do Demônio
        etherealms.races.item.ModItems.register(modBus);                  // Cristal de Renascimento                                         // dados do jogador (raça + aparência, ficha, assinatura)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> etherealms.races.race.SkillEffects.forget(e.getEntity().getUUID()));   // recargas não vazam entre sessões/mundos
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> etherealms.races.race.SkillEffects.clearAll());
        modBus.addListener(ModNetwork::register);                         // pacote cliente → servidor (criação do personagem)
        if (FMLEnvironment.dist == Dist.CLIENT) ClientInit.init(modBus);  // só cliente: nunca carrega no servidor dedicado
    }
}
