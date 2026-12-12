package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, StarkArmoryMod.MOD_ID);

    public static final RegistryObject<SimpleParticleType> REPULSOR_SPARK =
            PARTICLES.register("repulsor_spark", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> THRUSTER_FLAME =
            PARTICLES.register("thruster_flame", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> NANITE_HEX =
            PARTICLES.register("nanite_hex", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> SUPERSONIC_SHIMMER =
            PARTICLES.register("supersonic_shimmer", () -> new SimpleParticleType(true));

    private ModParticles() {}
}
