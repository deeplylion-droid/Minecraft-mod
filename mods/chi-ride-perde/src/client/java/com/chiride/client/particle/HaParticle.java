package com.chiride.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** "HA!", bigger and bigger, that goes up and disappears. */
public class HaParticle extends SingleQuadParticle {
    private static final int[] COLOURS = {0xFFE048, 0xFF9038, 0xFF5858, 0xFFFFFF};
    private final float size;
    private final float tilt;

    protected HaParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.friction = 0.94F;
        this.hasPhysics = false;
        this.lifetime = 24 + this.random.nextInt(8);
        this.size = 0.2F + this.random.nextFloat() * 0.08F;
        this.quadSize = this.size * 0.3F;
        int c = COLOURS[this.random.nextInt(COLOURS.length)];
        this.setColor((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F);
        this.tilt = (this.random.nextFloat() - 0.5F) * 0.7F;
        this.roll = this.oRoll = this.tilt;
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        this.roll = this.tilt + 0.12F * Mth.sin(this.age * 0.9F);
        this.quadSize = this.size * Math.min(1.0F, 0.3F + this.age * 0.14F);
        this.setAlpha(Math.min(1.0F, (this.lifetime - this.age) / 8.0F));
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
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new HaParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
