package com.naufraghi.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A twinkle: it opens, turns a little and closes, always bright (the frames of the sprite set are its life). */
public class ShineParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final float size;

    ShineParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.0F;
        this.friction = 0.9F;
        this.hasPhysics = false;
        this.lifetime = 10 + this.random.nextInt(8);
        this.size = 0.07F + this.random.nextFloat() * 0.06F;
        this.quadSize = 0.0F;
        this.roll = this.oRoll = (this.random.nextFloat() - 0.5F) * 0.6F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        this.roll += 0.04F;
        if (!this.removed) {
            this.setSpriteFromAge(this.sprites);
        }
    }

    @Override
    public float getQuadSize(float partial) {
        float t = Mth.clamp((this.age + partial) / this.lifetime, 0.0F, 1.0F);
        return this.size * Mth.sin(Mth.PI * t);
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
            return new ShineParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
