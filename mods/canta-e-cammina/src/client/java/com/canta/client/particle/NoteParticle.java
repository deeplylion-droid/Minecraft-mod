package com.canta.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A note of the song: it goes up swinging, each in its own colour. */
public class NoteParticle extends SingleQuadParticle {
    private final float phase;
    private final float swing;

    NoteParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.lifetime = 30 + this.random.nextInt(16);
        this.quadSize = 0.075F + this.random.nextFloat() * 0.03F;
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.swing = 0.25F + this.random.nextFloat() * 0.2F;
        int rgb = Mth.hsvToRgb(this.random.nextFloat(), 0.5F, 1.0F);
        this.setColor((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F);
        this.setAlpha(0.0F);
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
        float t = (float) this.age / this.lifetime;
        this.setAlpha(Math.min(1.0F, 6.0F * t) * Math.min(1.0F, 3.0F * (1.0F - t)));
        this.roll = Mth.sin(this.phase + this.age * this.swing) * 0.35F;
        this.x += this.xd + Mth.cos(this.phase + this.age * this.swing) * 0.012;
        this.y += this.yd;
        this.z += this.zd;
        this.xd *= 0.94;
        this.zd *= 0.94;
        this.yd *= 0.985;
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
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new NoteParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
