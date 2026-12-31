package br.com.nymora.runas;

import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public enum Chime {
    OPEN,CLOSE,PAGE,STUDY,INK,MISS,SUCCESS,DISCOVERY,PREPARE,TOUCH,FORM,RESONANCE,SPIRIT,IMPACT,ASCEND,ARRIVE,DAWN,THREAD,ANSWER,RISE,RELEASE,HOME,
    STROKE,SEAL,INK_END,HEARTBEAT,GATHER,CROSS,SETTLE,FRACTURE,SHIFT,SNAP,COLLAPSE,ACTIVATE,ABSORB,SEARCH,ABSORB_SHORT,SEARCH_SHORT,CORE;
    private Supplier<SoundEvent> value;
    static void register(net.neoforged.bus.api.IEventBus bus){
        var events=DeferredRegister.create(net.minecraft.core.registries.Registries.SOUND_EVENT,"nymora_runas");
        for(var c:values()){
            String key=c.name().toLowerCase(java.util.Locale.ROOT);
            c.value=events.register(key,()->SoundEvent.createVariableRangeEvent(Runas.id(key)));
        }
        events.register(bus);
    }
    public SoundEvent sound(){return value.get();}
}
