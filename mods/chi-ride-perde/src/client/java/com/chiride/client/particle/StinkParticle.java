package com.chiride.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A small brown-green cloud. */
public class StinkParticle extends SingleQuadParticle {
    private final float size;

    protected StinkParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd + 0.015;
        this.zd = zd;
        this.friction = 0.9F;
        this.hasPhysics = false;
        this.lifetime = 26 + this.random.nextInt(18);
        this.size = 0.2F + this.random.nextFloat() * 0.16F;
        this.quadSize = this.size * 0.4F;
        float k = 0.85F + this.random.nextFloat() * 0.15F;
        this.setColor(0.66F * k, 0.72F * k, 0.22F * k);
        this.setAlpha(0.0F);
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
    }

    @Override
    public void tick() {
        super.tick();
        this.quadSize = this.size * (0.4F + 0.9F * this.age / this.lifetime);
        this.setAlpha(0.85F * Math.min(1.0F, this.age / 3.0F) * Math.min(1.0F, (this.lifetime - this.age) / 12.0F));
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
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new StinkParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
