package dev.nullaperture.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * 3 Custom Animated Pixel-Art Particles + 1 Environmental VFX Particle (8 frames each).
 */
public final class NullApertureParticles {
    private NullApertureParticles() {}

    public static class PixelVfxParticle extends TextureSheetParticle {
        private final SpriteSet sprites;
        private final boolean emissive;
        private final float scaleGrowth;
        private final float drag;

        protected PixelVfxParticle(ClientLevel level, double x, double y, double z,
                                   double vx, double vy, double vz,
                                   SpriteSet sprites, int lifetime, float startSize,
                                   float scaleGrowth, float drag, boolean emissive, float alpha) {
            super(level, x, y, z, vx, vy, vz);
            this.sprites = sprites;
            this.lifetime = lifetime;
            this.quadSize = startSize;
            this.scaleGrowth = scaleGrowth;
            this.drag = drag;
            this.emissive = emissive;
            this.alpha = alpha;
            this.xd = vx;
            this.yd = vy;
            this.zd = vz;
            this.hasPhysics = false;
            this.setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            this.move(this.xd, this.yd, this.zd);
            this.xd *= drag;
            this.yd *= drag;
            this.zd *= drag;
            this.quadSize = Math.max(0.05f, this.quadSize + scaleGrowth);
            this.setSpriteFromAge(this.sprites);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        protected int getLightColor(float partialTick) {
            return emissive ? 0x00F000F0 : super.getLightColor(partialTick);
        }
    }

    public static class VoidShearProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public VoidShearProvider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 22, 1.15f, -0.02f, 0.96f, true, 0.98f);
        }
    }

    public static class ApertureEmberProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public ApertureEmberProvider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 34, 0.85f, -0.01f, 0.95f, true, 0.98f);
        }
    }

    public static class VoxelAshProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public VoxelAshProvider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 85, 2.85f, 0.055f, 0.97f, false, 0.82f);
        }
    }

    public static class VacuumShimmerProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public VacuumShimmerProvider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 26, 1.35f, -0.035f, 0.98f, true, 0.78f);
        }
    }
}
