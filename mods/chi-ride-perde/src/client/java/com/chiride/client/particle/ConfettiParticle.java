package com.chiride.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Paper of all colours: it flies up, then comes down turning, and stays on the ground for a while. */
public class ConfettiParticle extends SingleQuadParticle {
    private static final int[] COLOURS = {0xFF4848, 0xFFC830, 0x48D860, 0x40A8FF, 0xE860F0, 0xFF8830, 0xF8F8F8};
    private final float turn;
    private final float sway;

    protected ConfettiParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.32F;
        this.friction = 0.9F;
        this.lifetime = 60 + this.random.nextInt(50);
        this.quadSize = 0.05F + this.random.nextFloat() * 0.035F;
        int c = COLOURS[this.random.nextInt(COLOURS.length)];
        this.setColor((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F);
        this.turn = (this.random.nextFloat() - 0.5F) * 0.7F;
        this.sway = this.random.nextFloat() * 6.0F;
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        if (!this.onGround) {
            this.roll += this.turn;
            this.xd += Mth.sin(this.age * 0.35F + this.sway) * 0.004;
            this.zd += Mth.cos(this.age * 0.31F + this.sway) * 0.004;
        }
        this.setAlpha(Math.min(1.0F, (this.lifetime - this.age) / 12.0F));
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
            return new ConfettiParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
