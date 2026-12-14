package com.tsunami.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * A puff thrown off the crest of a wave (white for water; the effects tint it in the element's colour):
 * it swells, slows down and fades. Bright ones (lava sparks, void motes) ignore the light around.
 */
public class FoamParticle extends SingleQuadParticle {
    private final float size;
    private boolean bright;

    FoamParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd + (this.random.nextFloat() - 0.5F) * 0.04F;
        this.yd = yd + (this.random.nextFloat() - 0.5F) * 0.04F;
        this.zd = zd + (this.random.nextFloat() - 0.5F) * 0.04F;
        this.gravity = 0.035F;
        this.friction = 0.9F;
        this.hasPhysics = false;
        this.lifetime = 18 + this.random.nextInt(22);
        this.size = 0.25F + this.random.nextFloat() * 0.45F;
        this.quadSize = this.size * 0.5F;
        this.roll = this.random.nextFloat() * 6.28F;
        this.oRoll = this.roll;
    }

    /** Tints the puff and makes it glow (or not). */
    public FoamParticle look(int rgb, boolean bright) {
        this.setColor(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F, (rgb & 255) / 255.0F);
        this.bright = bright;
        return this;
    }

    /** Lives this many ticks and starts this big. */
    public FoamParticle shape(int lifetime, float size) {
        this.lifetime = Math.max(2, lifetime);
        this.quadSize = size * 0.5F;
        return this;
    }

    public FoamParticle gravity(float gravity) {
        this.gravity = gravity;
        return this;
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) this.age / this.lifetime;
        this.quadSize = Math.max(this.quadSize, this.size * (0.5F + 0.6F * t));
        this.alpha = 1.0F - t * t;
        this.oRoll = this.roll;
        this.roll += 0.02F;
    }

    @Override
    public int getLightCoords(float partial) {
        return this.bright ? 0xF000F0 : super.getLightCoords(partial);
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
            return new FoamParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
