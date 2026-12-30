package br.com.nymora.events;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class AtmosphereParticles {
    public static final DeferredRegister<ParticleType<?>> TYPES =
        DeferredRegister.create(Registries.PARTICLE_TYPE, "nymora_events");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MIST =
        TYPES.register("mist", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ASH =
        TYPES.register("ash", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPORE =
        TYPES.register("spore", () -> new SimpleParticleType(false));
    private AtmosphereParticles() {}
}
