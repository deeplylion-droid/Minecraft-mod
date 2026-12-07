package com.natale.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

/** A twinkling sparkle, always bright: drifts, slows down, twinkles and fades. White unless tinted. */
public class GlitterParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final int offset;
    private final float size;

    GlitterParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(0, 3));
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.12F;
        this.friction = 0.88F;
        this.lifetime = 18 + this.random.nextInt(22);
        this.size = 0.07F + this.random.nextFloat() * 0.08F;
        this.quadSize = this.size;
        this.offset = this.random.nextInt(4);
        this.hasPhysics = false;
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
            return new GlitterParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
