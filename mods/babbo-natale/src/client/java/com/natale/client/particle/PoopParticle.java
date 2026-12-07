package com.natale.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/** A lump of reindeer poop: flies off a splat, falls heavily and leaves a brown smear where it lands. */
public class PoopParticle extends SingleQuadParticle {
    private static final FacingCameraMode FLAT = (target, camera, partial) -> target.set(new Quaternionf().rotationX(-Mth.HALF_PI));

    private final SpriteSet sprites;
    private boolean smear;
    private int smearAge;
    private final float smearSize;

    PoopParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom().nextInt(3), 4));
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 1.0F;
        this.friction = 0.98F;
        this.lifetime = 80 + this.random.nextInt(40);
        this.quadSize = 0.07F + this.random.nextFloat() * 0.07F;
        this.smearSize = 0.18F + this.random.nextFloat() * 0.22F;
        this.setSize(0.06F, 0.06F);
    }

    @Override
    public FacingCameraMode getFacingCameraMode() {
        return this.smear ? FLAT : FacingCameraMode.LOOKAT_XYZ;
    }

    @Override
    public void tick() {
        if (this.smear) {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (++this.smearAge > 160) {
                this.remove();
            }
            this.setAlpha(this.smearAge < 110 ? 1.0F : 1.0F - (this.smearAge - 110) / 50.0F);
            return;
        }
        super.tick();
        if (this.onGround && !this.removed) {
            this.smear = true;
            this.y += 0.012 + this.random.nextFloat() * 0.004;
            this.yo = this.y;
            this.quadSize = this.smearSize;
            this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
            this.setSprite(this.sprites.get(3 + this.random.nextInt(2), 4));
        }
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
            return new PoopParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
