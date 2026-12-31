package br.com.nymora.events;
import net.neoforged.neoforge.registries.DeferredRegister;

final class TabernaItems {
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("nymora_events");
    static {
        for(String name:new String[]{"taca_cheia","taca_vazia","carta_verso","carta_escudo","carta_oraculo","carta_brisa","carta_troca","carta_maldicao","carta_trapaca","carta_bencao","carta_beijo","carta_calma","carta_estimulante"})
            ITEMS.registerSimpleItem(name, new net.minecraft.world.item.Item.Properties().stacksTo(1));
    }
}
