package com.naufraghi.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A big drop of sea water thrown up by the whale: it flies its arc and is gone where it meets the sea again. */
public class WhaleDropParticle extends SingleQuadParticle {
    private final double sea;

    WhaleDropParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 1.0F;
        this.friction = 0.985F;
        this.hasPhysics = false;
        this.lifetime = 50 + this.random.nextInt(40);
        this.quadSize = 0.13F + this.random.nextFloat() * 0.17F;
        float g = 0.9F + this.random.nextFloat() * 0.1F;
        this.setColor(g, g, g);
        this.alpha = 0.92F;
        this.sea = level.getSeaLevel() - 0.15;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.yd < 0.0 && this.y < this.sea) {
            this.remove();
        }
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
            return new WhaleDropParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
