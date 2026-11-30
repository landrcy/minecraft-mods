package com.nanomultitool.registry;

import com.nanomultitool.NanoMultiToolMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, NanoMultiToolMod.MOD_ID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> NANO_SHARD =
            PARTICLES.register("nano_shard", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CRIMSON_STREAK =
            PARTICLES.register("crimson_streak", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PLASMA_RING =
            PARTICLES.register("plasma_ring", () -> new SimpleParticleType(true));

    private ModParticles() {
    }

    public static void register(IEventBus eventBus) {
        PARTICLES.register(eventBus);
    }
}
