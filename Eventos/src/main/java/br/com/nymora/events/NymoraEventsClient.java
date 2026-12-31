package br.com.nymora.events;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import br.com.nymora.events.tavernclient.TavernDrinkRendering;
import br.com.nymora.events.tavernclient.TavernHud;
import br.com.nymora.events.tavernclient.TavernDrinkState;
import br.com.nymora.events.tavernclient.TavernCamera;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
@Mod(value="nymora_events",dist=Dist.CLIENT)
public final class NymoraEventsClient {
    public NymoraEventsClient(IEventBus modBus,ModContainer container){
        TavernDrinkPayload.setClientReceiver(TavernDrinkState::receive);
        TavernHudPayload.setClientReceiver(TavernHud::receive);
        NeoForge.EVENT_BUS.addListener(TavernHud::render);
        NeoForge.EVENT_BUS.addListener(br.com.nymora.events.tavernclient.TavernWorldFx::render);
        NeoForge.EVENT_BUS.addListener(br.com.nymora.events.tavern.client.DemonRenderer::world);
        modBus.addListener(TavernDrinkRendering::layers);
        NeoForge.EVENT_BUS.addListener(TavernDrinkRendering::hand);
        NeoForge.EVENT_BUS.addListener(TavernCamera::fov);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,br.com.nymora.events.tavernclient.TavernCollapse::pre);
        NeoForge.EVENT_BUS.addListener(br.com.nymora.events.tavernclient.TavernCollapse::post);
        NeoForge.EVENT_BUS.addListener(br.com.nymora.events.tavernclient.TavernCollapse::hand);
        NeoForge.EVENT_BUS.addListener(TavernCamera::angles);
        NeoForge.EVENT_BUS.addListener(TavernCamera::hideVanillaLayers);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event)->{TavernDrinkState.tick();TavernHud.tick();TavernCamera.tick();br.com.nymora.events.tavernclient.TavernCollapse.tick();br.com.nymora.events.tavern.client.DemonRenderer.keepSceneVisible();});
        container.registerExtensionPoint(IConfigScreenFactory.class,ConfigurationScreen::new);
    }
}
