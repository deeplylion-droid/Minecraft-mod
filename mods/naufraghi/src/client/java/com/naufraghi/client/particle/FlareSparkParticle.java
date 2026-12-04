package com.naufraghi.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A red spark shed by a flare: bright, falling slowly, shrinking as it burns out. */
public class FlareSparkParticle extends SingleQuadParticle {
    private final float size;

    FlareSparkParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd + (this.random.nextFloat() - 0.5F) * 0.05F;
        this.yd = yd + (this.random.nextFloat() - 0.5F) * 0.05F;
        this.zd = zd + (this.random.nextFloat() - 0.5F) * 0.05F;
        this.gravity = 0.06F;
        this.friction = 0.95F;
        this.hasPhysics = true;
        this.lifetime = 24 + this.random.nextInt(30);
        this.size = 0.08F + this.random.nextFloat() * 0.1F;
        this.quadSize = this.size;
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) this.age / this.lifetime;
        this.quadSize = this.size * (1.0F - t * t);
        this.alpha = 1.0F - t * t * t;
    }

    @Override
    public int getLightCoords(float partial) {
        return 0xF000F0;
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
            return new FlareSparkParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
