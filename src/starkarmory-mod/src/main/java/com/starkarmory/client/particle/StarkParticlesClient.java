package com.starkarmory.client.particle;

import com.starkarmory.registry.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;

/**
 * Registers all 4 custom 8-frame animated Stark Armory particles & environmental VFX:
 * 1. repulsor_spark (electric cyan-white plasma burst)
 * 2. thruster_flame (ion-cyan -> gold-orange rocket plume)
 * 3. nanite_hex (assembling crimson/gold/cyan micro-nanite cluster)
 * 4. supersonic_shimmer (translucent expanding supersonic vapor/shock ring VFX)
 */
public final class StarkParticlesClient {
    private StarkParticlesClient() {}

    public static void registerProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.REPULSOR_SPARK.get(), sprites ->
                (type, level, x, y, z, vx, vy, vz, rng) -> new AnimatedStarkParticle(level, x, y, z, vx, vy, vz, sprites, 10, 0.24f, 0.92f, false, rng));
        event.registerSpriteSet(ModParticles.THRUSTER_FLAME.get(), sprites ->
                (type, level, x, y, z, vx, vy, vz, rng) -> new AnimatedStarkParticle(level, x, y, z, vx, vy, vz, sprites, 11, 0.28f, 0.90f, false, rng));
        event.registerSpriteSet(ModParticles.NANITE_HEX.get(), sprites ->
                (type, level, x, y, z, vx, vy, vz, rng) -> new AnimatedStarkParticle(level, x, y, z, vx, vy, vz, sprites, 14, 0.22f, 0.88f, false, rng));
        event.registerSpriteSet(ModParticles.SUPERSONIC_SHIMMER.get(), sprites ->
                (type, level, x, y, z, vx, vy, vz, rng) -> new AnimatedStarkParticle(level, x, y, z, vx, vy, vz, sprites, 12, 0.42f, 0.94f, true, rng));
    }

    public static class AnimatedStarkParticle extends SingleQuadParticle {
        private final SpriteSet sprites;
        private final boolean expandRing;
        private final float baseSize;

        protected AnimatedStarkParticle(
                ClientLevel level, double x, double y, double z,
                double vx, double vy, double vz,
                SpriteSet sprites, int lifetime, float size, float friction,
                boolean expandRing, RandomSource rng
        ) {
            super(level, x, y, z, vx, vy, vz, sprites.first());
            this.sprites = sprites;
            this.lifetime = lifetime + rng.nextInt(4);
            this.baseSize = size;
            this.quadSize = size;
            this.friction = friction;
            this.gravity = 0.0f;
            this.expandRing = expandRing;
            this.setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (!this.removed) {
                this.setSpriteFromAge(this.sprites);
                float t = (float) this.age / (float) Math.max(1, this.lifetime);
                if (this.expandRing) {
                    this.quadSize = this.baseSize * (0.75f + t * 1.45f);
                    this.alpha = Math.max(0.05f, 0.85f * (1.0f - t));
                } else {
                    this.quadSize = this.baseSize * (1.0f - t * 0.35f);
                }
            }
        }

        @Override
        public SingleQuadParticle.Layer getLayer() {
            return SingleQuadParticle.Layer.TRANSLUCENT;
        }

        @Override
        protected int getLightCoords(float partialTick) {
            return LightCoordsUtil.FULL_BRIGHT;
        }
    }
}
