package com.natale.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * A soft puff that swells and drifts: sickly green stink by default; the spawner tints it (dark grey for
 * the storm cloud over the naughty elves) and may shorten its life.
 */
public class StinkParticle extends SingleQuadParticle {
    private final float from;
    private final float to;
    public float maxAlpha = 0.7F;

    StinkParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = -0.015F;
        this.friction = 0.93F;
        this.lifetime = 40 + this.random.nextInt(35);
        this.from = 0.2F + this.random.nextFloat() * 0.15F;
        this.to = this.from * (2.2F + this.random.nextFloat());
        this.quadSize = this.from;
        this.roll = this.oRoll = this.random.nextFloat() * 6.28F;
        float k = 0.85F + this.random.nextFloat() * 0.15F;
        this.setColor(0.5F * k, 0.66F * k, 0.16F * k);
        this.hasPhysics = false;
    }

    /** Size range and life, for the spawner. */
    public StinkParticle shape(float size, int life) {
        this.quadSize = size * 0.6F;
        this.lifetime = life;
        return this;
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        super.tick();
        float t = (float) this.age / this.lifetime;
        this.quadSize = this.from + (this.to - this.from) * (float) Math.sqrt(t);
        this.roll += 0.02F;
        this.setAlpha(this.maxAlpha * (t < 0.15F ? t / 0.15F : t < 0.6F ? 1.0F : 1.0F - (t - 0.6F) / 0.4F));
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                       RandomSource random) {
            return new StinkParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
