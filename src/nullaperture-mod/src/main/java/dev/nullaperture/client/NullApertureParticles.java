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

        private final ParticleRenderType renderType;

        protected PixelVfxParticle(ClientLevel level, double x, double y, double z,
                                   double vx, double vy, double vz,
                                   SpriteSet sprites, int lifetime, float startSize,
                                   float scaleGrowth, float drag, boolean emissive, float alpha, ParticleRenderType renderType) {
            super(level, x, y, z, vx, vy, vz);
            this.sprites = sprites;
            this.lifetime = lifetime;
            this.quadSize = startSize;
            this.scaleGrowth = scaleGrowth;
            this.drag = drag;
            this.emissive = emissive;
            this.alpha = alpha;
            this.renderType = renderType;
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
            return renderType;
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
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 22, 1.05f, -0.02f, 0.96f, true, 0.98f, ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT);
        }
    }

    public static class ApertureEmberProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public ApertureEmberProvider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 34, 0.65f, -0.01f, 0.95f, true, 0.98f, ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT);
        }
    }

    public static class VoxelAshProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public VoxelAshProvider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 55, 0.42f, -0.003f, 0.96f, false, 1.0f, ParticleRenderType.PARTICLE_SHEET_OPAQUE);
        }
    }

    public static class VacuumShimmerProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public VacuumShimmerProvider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PixelVfxParticle(level, x, y, z, vx, vy, vz, sprites, 26, 0.95f, -0.025f, 0.98f, true, 0.72f, ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT);
        }
    }
}
