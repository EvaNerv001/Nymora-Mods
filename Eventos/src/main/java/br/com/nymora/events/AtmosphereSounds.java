package br.com.nymora.events;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
public final class AtmosphereSounds {
    public static final DeferredRegister<SoundEvent> TYPES=DeferredRegister.create(Registries.SOUND_EVENT,"nymora_events");
    public static final DeferredHolder<SoundEvent,SoundEvent> FOREST_WIND=add("forest_wind"), ASH_WIND=add("ash_wind"), END_WIND=add("end_wind"), ECLIPSE=add("eclipse");
    private static DeferredHolder<SoundEvent,SoundEvent> add(String name){
        return TYPES.register(name,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("nymora_events",name)));
    }
}
