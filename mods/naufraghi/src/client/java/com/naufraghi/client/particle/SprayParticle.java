package com.naufraghi.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A droplet of spray: carried flat by the wind, sinking a little, gone when it hits something. */
public class SprayParticle extends SingleQuadParticle {
    SprayParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd + (this.random.nextFloat() - 0.5F) * 0.08F;
        this.yd = yd + (this.random.nextFloat() - 0.5F) * 0.06F;
        this.zd = zd + (this.random.nextFloat() - 0.5F) * 0.08F;
        this.gravity = 0.25F;
        this.friction = 0.99F;
        this.hasPhysics = true;
        this.lifetime = 14 + this.random.nextInt(14);
        this.quadSize = 0.035F + this.random.nextFloat() * 0.05F;
        float g = 0.82F + this.random.nextFloat() * 0.18F;
        this.setColor(g * 0.93F, g * 0.97F, g);
        this.alpha = 0.75F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.onGround) {
            this.remove();
            return;
        }
        float t = (float) this.age / this.lifetime;
        this.alpha = t < 0.7F ? 0.75F : 0.75F * (1.0F - (t - 0.7F) / 0.3F);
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
            return new SprayParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
