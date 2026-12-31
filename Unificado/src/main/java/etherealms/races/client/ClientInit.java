package etherealms.races.client;
import etherealms.races.client.render.HardenedSkin;

import etherealms.races.client.render.RaceLayer;
import etherealms.races.client.render.RaceModels;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Só no cliente: liga a camada que desenha o modelo da raça em cada jogador e relê os modelos no F3+T. */
public final class ClientInit {
    public static void init(IEventBus modBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.screen.BardScreen::showResult);
        etherealms.races.client.render.BardRecitalFx.register();
        etherealms.races.network.BardPacket.receive = etherealms.races.client.screen.BardScreen::receive;
        etherealms.races.network.LutePacket.receive = etherealms.races.client.screen.BardScreen::instrument;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.LuteLayer::onHand);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Render.Pre e) -> etherealms.races.client.render.RaceLayer.SCREEN_PASS = true);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Render.Post e) -> etherealms.races.client.render.RaceLayer.SCREEN_PASS = false);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.RaceLayer::onArm);   // 1ª pessoa: braço do modelo
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.WaterTridentFx::onRender);   // Tridente de Água do Tritão
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CocoonFx::onRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CloudFx::onRender);          // Nuvem do Pó de Fada         // Casulo Feérico da Fada
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.PounceFxRenderer::onRender);   // corte do bote (todos os jogadores, 1ª pessoa também)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.MaskFxRenderer::onRender);   // Máscara Oni: sons, brasas, ondas do grito
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.MaskFxRenderer::onCamera);   // Máscara Oni: tremor de câmera + olhar para cima (1ª pessoa)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.MaskFxRenderer::onFov);   // Máscara Oni: FOV
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.ImpFriend::onHand);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.ImpFriend::onCamera);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.ImpPet::input);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.ImpPet::onHand);   // mão do carinho em 1ª pessoa
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.MaskFirstPerson::onHand);   // Máscara Oni em 1ª pessoa: braços + máscara
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.DemonFirstPerson::onHand);   // habilidades do Demônio em 1ª pessoa: braços
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SmashFirstPerson::onHand);   // Z do Oni em 1ª pessoa: braços + kanabô
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SmashFxRenderer::onRender);   // esmagar o chão: rachadura, destroços
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SmashFxRenderer::onCamera);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.DragonFxRenderer::onRender);   // Draconato: fogo, brasas, sons, faíscas das escamas
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.DragonFxRenderer::onCamera);   // Sopro de Fogo: câmera (1ª pessoa)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.DragonFxRenderer::onFov);      // Sopro de Fogo: FOV
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.DragonBreathFirstPerson::onHand);   // Sopro de Fogo em 1ª pessoa: braços
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.NightEyesFx::onGui);      // 1ª pessoa: clarão na tela
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Pre e) -> { var mc = net.minecraft.client.Minecraft.getInstance(); etherealms.races.race.MaskState.frame(mc.level != null, mc.isPaused()); });   // relógio da Máscara Oni: para na pausa
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> { etherealms.races.race.PeakLeapState.clear(); etherealms.races.race.SatyrDashState.clear(); etherealms.races.race.CrystalState.clear(); HardenedSkin.clear(); });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) -> { HardenedSkin.tick(); RaceModels.clientTick(); });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.client.player.AbstractClientPlayer p) { etherealms.races.race.PeakLeapState.update(p.getId(), -1); etherealms.races.race.CrystalState.remove(p.getId()); }
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true, net.neoforged.neoforge.client.event.RenderArmEvent.class, etherealms.races.client.render.CrystalLayer::onArm);   // cristais em 1ª pessoa
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> etherealms.races.race.CrystalState.clear());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, etherealms.races.client.render.MimicRenderer::preRender);   // Imitação do Slime: desenha a criatura no lugar do jogador
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.MimicRenderer::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.EntityMaps::tick);            // limpa estados de entidades que sumiram (sem vazar memória)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> etherealms.races.client.render.EntityMaps.clear());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SlimeSquish::tick);         // Slime: amassa ao cair, estica ao pular
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SlimeSquish::preRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SlimeSquish::postRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SlimeTrail::tick);          // Slime: rastro de gosma no chão
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialDamage::tick);     // Celestial: degradação da armadura (física, partículas, panes)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialOverload::tick);   // Celestial: Sobrecarga Crítica (animação)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialOverload::onCamera);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialOverload::onFov);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialOverload::onGui);        // impact frame: tela branca
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialVfx::tick);       // efeitos da Sobrecarga (próprios, sem Photon)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialVfx::onRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.GrappleFx::tick);          // Gancho Mecânico do Humano: gancho + corda
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.GrappleFx::onRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.GrenadeFx::tick);          // Granada de Redstone do Humano: granada 3D + explosão
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.GrenadeFx::onRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> etherealms.races.client.render.GrenadeFx.clear());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> etherealms.races.race.GrappleState.clear());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.CelestialRepair::tick);     // Celestial: núcleo + drones da Autorreparação
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.SlimeTrail::onRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> etherealms.races.client.render.MimicRenderer.clear());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.PhantomReflexFx::onRender);   // Kitsune: espírito, silhueta, fumaça
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, etherealms.races.client.render.PhantomReflexFx::preRender);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.PhantomReflexFx::postRender);
        modBus.addListener(ClientInit::addLayers);
        modBus.addListener(etherealms.races.client.render.UnicornRenderer::register);
        modBus.addListener(etherealms.races.client.render.UnholyRenderers::register);   // Portal Profano (X do Demônio)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.ForestAuraRenderer::onRender);
        modBus.addListener(etherealms.races.client.render.ForestAuraRenderer::register);   // Bênção da Floresta (Z do Elfo)
        modBus.addListener(etherealms.races.client.render.AstralLeafParticle::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.NinefoldFx::onRender);   // Kitsune Z: projéteis, explosão, fumaça e onda 2D
        modBus.addListener(etherealms.races.client.render.ShadowSlashParticle::register);
        modBus.addListener(etherealms.races.client.render.AstralArrowRenderer::register);
        modBus.addListener(etherealms.races.client.render.HellChainsRenderer::register);   // Correntes do Inferno (Z do Demônio)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(etherealms.races.client.render.HellChainsRenderer::onFov);   // preso nas correntes: sem zoom
        etherealms.races.client.ImpKey.init(modBus);                      // tecla V: interagir com o diabrete
        etherealms.races.client.SkillHud.init(modBus);                    // HUD das habilidades + teclas Z / X
        modBus.addListener(ClientInit::reloaders);
    }
    private static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (var type : e.getEntityTypes()) {
            if (e.getRenderer(type) instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?,?> living)
                etherealms.races.client.render.VenomMarkLayer.attach(living);
        }
        for (PlayerSkin.Model m : e.getSkins()) if (e.getSkin(m) instanceof PlayerRenderer pr) { etherealms.races.client.render.VenomMarkLayer.attach(pr); pr.addLayer(new RaceLayer(pr)); pr.addLayer(new etherealms.races.client.render.LuteLayer(pr, m)); pr.addLayer(new etherealms.races.client.render.ChestLayer(pr)); pr.addLayer(new etherealms.races.client.render.NightEyesLayer(pr)); pr.addLayer(new etherealms.races.client.render.KanaboLayer(pr)); }
    }
    private static void reloaders(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener) rm -> { RaceModels.reload(); ClientCommands.reloadNaga(); HardenedSkin.clear(); });   // F3+T: relê modelos e texturas
    }
    private ClientInit() {}
}
