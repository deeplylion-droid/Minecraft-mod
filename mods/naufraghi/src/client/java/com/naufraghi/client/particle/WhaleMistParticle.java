package com.naufraghi.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * A big soft puff of spray: the whale's blow hanging in the air, the foam where it falls. It keeps
 * the push it is given for a moment, swells, drifts and thins out.
 */
public class WhaleMistParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final float size;

    WhaleMistParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        this(level, x, y, z, xd, yd, zd, sprites, 1.0F);
    }

    WhaleMistParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, float scale) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.06F;
        this.friction = 0.9F;
        this.hasPhysics = false;
        this.lifetime = 34 + this.random.nextInt(26);
        this.size = (0.55F + this.random.nextFloat() * 0.5F) * scale;
        if (scale < 1.0F) {
            this.gravity = 0.0F;
            this.lifetime = 22 + this.random.nextInt(16);
        }
        this.quadSize = this.size * 0.5F;
        float g = 0.9F + this.random.nextFloat() * 0.1F;
        this.setColor(g * 0.95F, g * 0.98F, g);
        this.alpha = 0.8F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) this.age / this.lifetime;
        this.quadSize = this.size * (0.5F + 1.6F * (float) Math.sqrt(t));
        this.alpha = t < 0.35F ? 0.8F : 0.8F * (1.0F - (t - 0.35F) / 0.65F);
        if (!this.removed) {
            this.setSpriteFromAge(this.sprites);
        }
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    /** The small foam along its sides. */
    public static class Foam implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Foam(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                       RandomSource random) {
            return new WhaleMistParticle(level, x, y, z, xd, yd, zd, this.sprites, 0.36F);
        }
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                       RandomSource random) {
            return new WhaleMistParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
