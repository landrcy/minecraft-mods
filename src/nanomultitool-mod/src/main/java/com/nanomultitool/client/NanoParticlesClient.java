package com.nanomultitool.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Custom full-bright client particles for Nano Multi-Tool:
 * - NanoShardParticle: tumbling obsidian-crimson micro-nanobots during morphs & strikes
 * - CrimsonStreakParticle: sharp glowing plasma streaks on arrows & cleaves
 * - PlasmaRingParticle: rapidly expanding crimson shockwave ring on MEGA impacts (replaces vanilla explosion!)
 */
public final class NanoParticlesClient {
    private NanoParticlesClient() {
    }

    public static final class NanoShardParticle extends TextureSheetParticle {
        private final float spinSpeed;

        NanoShardParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, xd, yd, zd);
            this.pickSprite(sprites);
            this.lifetime = 10 + this.random.nextInt(10);
            this.quadSize = 0.10F + this.random.nextFloat() * 0.09F;
            this.gravity = 0.04F;
            this.friction = 0.90F;
            this.xd = xd + (this.random.nextDouble() - 0.5) * 0.08;
            this.yd = yd + (this.random.nextDouble() - 0.5) * 0.08;
            this.zd = zd + (this.random.nextDouble() - 0.5) * 0.08;
            this.roll = this.random.nextFloat() * 6.28F;
            this.oRoll = this.roll;
            this.spinSpeed = (this.random.nextFloat() - 0.5F) * 0.55F;
        }

        @Override
        public void tick() {
            super.tick();
            this.oRoll = this.roll;
            this.roll += this.spinSpeed;
            float frac = this.age / (float) this.lifetime;
            this.alpha = Math.max(0.0F, 1.0F - frac * frac);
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
                return new NanoShardParticle(level, x, y, z, xd, yd, zd, this.sprites);
            }
        }
    }

    public static final class CrimsonStreakParticle extends TextureSheetParticle {
        CrimsonStreakParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, xd, yd, zd);
            this.pickSprite(sprites);
            this.lifetime = 8 + this.random.nextInt(7);
            this.quadSize = 0.18F + this.random.nextFloat() * 0.14F;
            this.gravity = 0.0F;
            this.friction = 0.86F;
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
                return new CrimsonStreakParticle(level, x, y, z, xd, yd, zd, this.sprites);
            }
        }
    }

    public static final class PlasmaRingParticle extends TextureSheetParticle {
        PlasmaRingParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, 0, 0, 0);
            this.pickSprite(sprites);
            this.lifetime = 14;
            this.quadSize = 0.35F;
            this.gravity = 0.0F;
            this.hasPhysics = false;
        }

        @Override
        public void tick() {
            super.tick();
            float frac = this.age / (float) this.lifetime;
            this.quadSize = 0.35F + (float) Math.sqrt(frac) * 2.85F;
            this.alpha = Math.max(0.0F, (1.0F - frac) * 0.95F);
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
                return new PlasmaRingParticle(level, x, y, z, this.sprites);
            }
        }
    }
}
