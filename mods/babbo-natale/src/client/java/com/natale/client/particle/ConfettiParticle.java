package com.natale.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * A scrap of coloured paper: thrown out fast, then it flutters down slowly, swaying and spinning, and
 * lies on the ground a moment before it fades. Christmas colours unless the spawner tints it.
 */
public class ConfettiParticle extends SingleQuadParticle {
    /** Red, green, gold, white, blue, pink, silver. */
    public static final int[] PALETTE = {0xE8202A, 0x1E9E46, 0xF2C230, 0xFFFFFF, 0x2F6FE0, 0xF06AA8, 0xC8D0D8};

    private float spin;
    private final float phase;
    private final float sway;

    ConfettiParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.45F;
        this.friction = 0.9F;
        this.lifetime = 80 + this.random.nextInt(70);
        this.quadSize = 0.055F + this.random.nextFloat() * 0.05F;
        this.spin = (this.random.nextFloat() - 0.5F) * 0.7F;
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.sway = 0.004F + this.random.nextFloat() * 0.006F;
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
        int c = PALETTE[this.random.nextInt(PALETTE.length)];
        this.setColor((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F);
        this.setSize(0.05F, 0.05F);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        super.tick();
        if (this.onGround) {
            this.spin *= 0.5F;
            this.xd *= 0.5;
            this.zd *= 0.5;
        } else {
            // paper does not fall like a stone
            if (this.yd < -0.055) {
                this.yd = -0.055;
            }
            this.xd += Mth.sin(this.age * 0.33F + this.phase) * this.sway;
            this.zd += Mth.cos(this.age * 0.29F + this.phase) * this.sway;
        }
        this.roll += this.spin;
        float t = (float) this.age / this.lifetime;
        this.setAlpha(t < 0.8F ? 1.0F : 1.0F - (t - 0.8F) / 0.2F);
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
            return new ConfettiParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
