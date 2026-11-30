package com.airsteppers.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Custom full-bright pure-white & silver-mist particles for Air Steppers v2.0 (zero blue tint!).
 */
public final class AirParticlesClient {
    private AirParticlesClient() {
    }

    public static final class WindWispParticle extends TextureSheetParticle {
        private final float spin;

        WindWispParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, xd, yd, zd);
            this.pickSprite(sprites);
            this.lifetime = 12 + this.random.nextInt(10);
            this.quadSize = 0.16F + this.random.nextFloat() * 0.14F;
            this.gravity = -0.015F;
            this.friction = 0.90F;
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.roll = this.random.nextFloat() * 6.28F;
            this.oRoll = this.roll;
            this.spin = (this.random.nextFloat() - 0.5F) * 0.45F;
        }

        @Override
        public void tick() {
            super.tick();
            this.oRoll = this.roll;
            this.roll += this.spin;
            float frac = this.age / (float) this.lifetime;
            this.alpha = Math.max(0.0F, (1.0F - frac) * 0.92F);
            this.quadSize *= 1.02F;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        public int getLightColor(float partialTick) {
            return LightTexture.FULL_BRIGHT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            @Override
            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
                return new WindWispParticle(level, x, y, z, xd, yd, zd, this.sprites);
            }
        }
    }

    public static final class WindSlashStreakParticle extends TextureSheetParticle {
        WindSlashStreakParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, xd, yd, zd);
            this.pickSprite(sprites);
            this.lifetime = 8 + this.random.nextInt(7);
            this.quadSize = 0.24F + this.random.nextFloat() * 0.18F;
            this.gravity = 0.0F;
            this.friction = 0.85F;
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.roll = this.random.nextFloat() * 6.28F;
            this.oRoll = this.roll;
        }

        @Override
        public void tick() {
            super.tick();
            float frac = this.age / (float) this.lifetime;
            this.alpha = Math.max(0.0F, 1.0F - frac);
            this.quadSize *= 0.94F;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        public int getLightColor(float partialTick) {
            return LightTexture.FULL_BRIGHT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            @Override
            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
                return new WindSlashStreakParticle(level, x, y, z, xd, yd, zd, this.sprites);
            }
        }
    }

    public static final class GhostMistParticle extends TextureSheetParticle {
        GhostMistParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, xd, yd, zd);
            this.pickSprite(sprites);
            this.lifetime = 16 + this.random.nextInt(12);
            this.quadSize = 0.28F + this.random.nextFloat() * 0.24F;
            this.gravity = -0.025F;
            this.friction = 0.92F;
            this.xd = xd;
            this.yd = yd + 0.02;
            this.zd = zd;
        }

        @Override
        public void tick() {
            super.tick();
            float frac = this.age / (float) this.lifetime;
            this.alpha = Math.max(0.0F, (1.0F - frac * frac) * 0.78F);
            this.quadSize *= 1.025F;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        public int getLightColor(float partialTick) {
            return LightTexture.FULL_BRIGHT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            @Override
            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
                return new GhostMistParticle(level, x, y, z, xd, yd, zd, this.sprites);
            }
        }
    }
}
