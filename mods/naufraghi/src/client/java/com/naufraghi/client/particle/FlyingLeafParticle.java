package com.naufraghi.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A bit of palm leaf torn off by the gale: it tumbles, rises and falls in the eddies, and lies where it lands for a moment. */
public class FlyingLeafParticle extends SingleQuadParticle {
    private final float spin;
    private final float phase;
    private int landed;

    FlyingLeafParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd * (0.75F + this.random.nextFloat() * 0.4F);
        this.yd = yd + 0.02F + this.random.nextFloat() * 0.1F;
        this.zd = zd * (0.75F + this.random.nextFloat() * 0.4F);
        this.gravity = 0.12F;
        this.friction = 0.995F;
        this.hasPhysics = true;
        this.lifetime = 50 + this.random.nextInt(50);
        this.quadSize = 0.09F + this.random.nextFloat() * 0.09F;
        float g = 0.7F + this.random.nextFloat() * 0.3F;
        this.setColor(g, g, g);
        this.spin = (this.random.nextBoolean() ? 1.0F : -1.0F) * (0.25F + this.random.nextFloat() * 0.45F);
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        if (this.onGround) {
            // a few moments on the sand, then it is gone
            this.xd *= 0.5;
            this.zd *= 0.5;
            if (++this.landed > 16) {
                this.remove();
            }
            return;
        }
        this.roll += this.spin;
        // eddies: the leaf goes up and down as it flies
        this.yd += Mth.sin(this.age * 0.35F + this.phase) * 0.012F;
        float t = (float) this.age / this.lifetime;
        this.alpha = t < 0.85F ? 1.0F : 1.0F - (t - 0.85F) / 0.15F;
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
            return new FlyingLeafParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
