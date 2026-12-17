package com.prigioni.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A banknote: jumps out, then flutters down swaying from side to side and turning, and lies a moment on the ground. */
public class BanknoteParticle extends SingleQuadParticle {
    private final float phase;
    private final float sway;

    BanknoteParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.xd = xd + (random.nextFloat() - 0.5F) * 0.12F;
        this.yd = yd + 0.08F + random.nextFloat() * 0.1F;
        this.zd = zd + (random.nextFloat() - 0.5F) * 0.12F;
        this.gravity = 0.35F;
        this.friction = 0.9F;
        this.lifetime = 50 + random.nextInt(40);
        this.quadSize = 0.14F + random.nextFloat() * 0.05F;
        this.phase = random.nextFloat() * Mth.TWO_PI;
        this.sway = 0.02F + random.nextFloat() * 0.025F;
        this.roll = random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.hasPhysics = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.onGround) {
            // falling like paper: never fast, swinging
            if (this.yd < -0.06) {
                this.yd = -0.06;
            }
            float t = this.age * 0.25F + this.phase;
            this.xd += Mth.cos(t) * this.sway;
            this.zd += Mth.sin(t * 0.8F) * this.sway;
            this.oRoll = this.roll;
            this.roll += Mth.sin(t) * 0.25F;
        } else {
            this.oRoll = this.roll;
            this.xd *= 0.5;
            this.zd *= 0.5;
        }
        float k = (float) this.age / this.lifetime;
        this.setAlpha(k < 0.8F ? 1.0F : 1.0F - (k - 0.8F) / 0.2F);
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
            return new BanknoteParticle(level, x, y, z, xd, yd, zd, this.sprites, random);
        }
    }
}
