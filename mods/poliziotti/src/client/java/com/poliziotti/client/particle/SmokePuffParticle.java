package com.poliziotti.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * A puff of the smoke bomb: a big soft ball of grey (now and then violet) smoke that swells and drifts.
 * Puffs that would start right in front of the eyes are not made, and the ones that drift close fade away: from
 * inside the cloud they would cover the whole screen with flat squares (the blindness of the cloud already does
 * the job).
 */
public class SmokePuffParticle extends SingleQuadParticle {
    /** No puffs closer than this to the camera (blocks). */
    private static final double CAMERA_GAP = 1.8;
    /** Puffs closer than this are invisible, and fade in over the next {@link #NEAR_FADE} blocks. */
    private static final double NEAR_CLEAR = 1.2;
    private static final double NEAR_FADE = 2.3;
    /**
     * The cloud's puffs start anywhere up to this high (blocks): vanilla puts them all on the ground, and the cloud
     * was a low carpet with the crook's head sticking out of it.
     */
    private static final double CLOUD_HEIGHT = 2.4;
    private final float size;

    SmokePuffParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd + (this.random.nextDouble() - 0.5) * 0.01;
        this.yd = yd;
        this.zd = zd + (this.random.nextDouble() - 0.5) * 0.01;
        this.gravity = -0.02F;
        this.friction = 0.94F;
        this.hasPhysics = true;
        this.lifetime = 50 + this.random.nextInt(40);
        this.size = 0.45F + this.random.nextFloat() * 0.45F;
        this.quadSize = this.size;
        float g = 0.72F + this.random.nextFloat() * 0.2F;
        if (this.random.nextInt(4) == 0) {
            this.setColor(g * 0.82F, g * 0.7F, g);
        } else {
            this.setColor(g, g, g * 1.02F > 1.0F ? 1.0F : g * 1.02F);
        }
        this.setAlpha(0.0F);
        this.roll = this.random.nextFloat() * (float) (Math.PI * 2.0);
        this.oRoll = this.roll;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.removed) {
            return;
        }
        float t = (float) this.age / this.lifetime;
        this.quadSize = this.size * (1.0F + 0.8F * t);
        float alpha = t < 0.12F ? t / 0.12F : (t > 0.6F ? 1.0F - (t - 0.6F) / 0.4F : 1.0F);
        // the puffs that drift up to the camera fade away (inside the cloud they would be big flat squares)
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        double d = Math.sqrt(cam.distanceToSqr(this.x, this.y, this.z));
        float near = (float) Math.max(0.0, Math.min(1.0, (d - NEAR_CLEAR) / NEAR_FADE));
        this.setAlpha(0.8F * alpha * near);
        this.oRoll = this.roll;
        this.roll += 0.01F;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        /** One in how many puffs is kept. */
        private final int keep;

        public Provider(SpriteSet sprites) {
            this(sprites, 1);
        }

        private Provider(SpriteSet sprites, int keep) {
            this.sprites = sprites;
            this.keep = keep;
        }

        /** For the cloud: thinned out, and spread from the ground up to {@link #CLOUD_HEIGHT}. */
        public static Provider cloud(SpriteSet sprites) {
            return new Provider(sprites, 5);
        }

        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                       RandomSource random) {
            if (this.keep > 1) {
                if (random.nextInt(this.keep) != 0) {
                    return null;
                }
                y += random.nextDouble() * CLOUD_HEIGHT;
            }
            Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
            if (cam.distanceToSqr(x, y, z) < CAMERA_GAP * CAMERA_GAP) {
                return null;
            }
            return new SmokePuffParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
