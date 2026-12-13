package com.poliziotti.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

/** A twinkle of gold, always bright: drifts, slows down, twinkles and fades. */
public class GoldSparkleParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final int offset;
    private final float size;

    GoldSparkleParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(0, 3));
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.1F;
        this.friction = 0.88F;
        this.lifetime = 16 + this.random.nextInt(20);
        this.size = 0.06F + this.random.nextFloat() * 0.07F;
        this.quadSize = this.size;
        this.offset = this.random.nextInt(4);
        this.hasPhysics = false;
        float w = this.random.nextFloat() * 0.2F;
        this.setColor(1.0F, 0.82F + w, 0.3F + w);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSprite(this.sprites.get((this.age / 2 + this.offset) % 4, 3));
        float t = (float) this.age / this.lifetime;
        this.quadSize = this.size * (1.0F - 0.5F * t);
        this.setAlpha(t < 0.6F ? 1.0F : 1.0F - (t - 0.6F) / 0.4F);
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
            return new GoldSparkleParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
