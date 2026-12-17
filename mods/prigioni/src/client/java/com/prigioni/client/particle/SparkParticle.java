package com.prigioni.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

/** A blue-white electric spark: shoots out, falls a little, flickers and is gone. */
public class SparkParticle extends SingleQuadParticle {
    SparkParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.xd = xd * 1.5 + (random.nextFloat() - 0.5F) * 0.2F;
        this.yd = yd * 1.5 + random.nextFloat() * 0.15F;
        this.zd = zd * 1.5 + (random.nextFloat() - 0.5F) * 0.2F;
        this.gravity = 0.6F;
        this.friction = 0.92F;
        this.lifetime = 6 + random.nextInt(8);
        this.quadSize = 0.05F + random.nextFloat() * 0.05F;
        this.hasPhysics = true;
    }

    @Override
    public void tick() {
        super.tick();
        float k = (float) this.age / this.lifetime;
        this.setAlpha(this.random.nextFloat() < 0.2F ? 0.3F : 1.0F - k * 0.6F);
        this.quadSize *= 0.93F;
    }

    @Override
    protected int getLightCoords(float partial) {
        return LightCoordsUtil.FULL_BRIGHT;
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
            return new SparkParticle(level, x, y, z, xd, yd, zd, this.sprites, random);
        }
    }
}
