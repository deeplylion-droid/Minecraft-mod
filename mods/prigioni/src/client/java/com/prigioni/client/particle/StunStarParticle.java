package com.prigioni.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A little yellow star going round above a stunned head, the cartoon way. */
public class StunStarParticle extends SingleQuadParticle {
    private final double cx;
    private final double cz;
    private final float radius;
    private float angle;

    StunStarParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.cx = x;
        this.cz = z;
        this.radius = 0.3F + random.nextFloat() * 0.15F;
        this.angle = random.nextFloat() * Mth.TWO_PI;
        this.lifetime = 30 + random.nextInt(20);
        this.quadSize = 0.09F + random.nextFloat() * 0.04F;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.setPos(this.cx + Mth.cos(this.angle) * this.radius, y, this.cz + Mth.sin(this.angle) * this.radius);
        this.xo = this.x;
        this.zo = this.z;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.oRoll = this.roll;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        this.angle += 0.32F;
        this.roll += 0.3F;
        this.setPos(this.cx + Mth.cos(this.angle) * this.radius, this.y + Mth.sin(this.age * 0.5F) * 0.01, this.cz + Mth.sin(this.angle) * this.radius);
        float k = (float) this.age / this.lifetime;
        this.setAlpha(k < 0.75F ? 1.0F : 1.0F - (k - 0.75F) / 0.25F);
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
            return new StunStarParticle(level, x, y, z, this.sprites, random);
        }
    }
}
