package etherealms.races.entity;

import etherealms.races.EtherealmsRaces;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Partículas próprias do mod. */
public final class ModParticles {
    private static final DeferredRegister<ParticleType<?>> REG = DeferredRegister.create(Registries.PARTICLE_TYPE, EtherealmsRaces.ID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ASTRAL_LEAF = REG.register("astral_leaf", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHADOW_SLASH = REG.register("shadow_slash", () -> new SimpleParticleType(false));
    public static void register(IEventBus bus) { REG.register(bus); }
    private ModParticles() {}
}
