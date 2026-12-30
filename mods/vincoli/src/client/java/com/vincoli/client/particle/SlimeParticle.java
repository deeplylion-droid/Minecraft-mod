package com.vincoli.client.particle;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/** What the snail leaves behind: a shiny blot flat on the ground, dry after ten seconds. The speed on x is the way it was going. */
public class SlimeParticle extends SingleQuadParticle {
    private final float yaw;

    SlimeParticle(ClientLevel level, double x, double y, double z, double yaw, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.yaw = (float) yaw;
        this.xd = this.yd = this.zd = 0.0;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.lifetime = 190 + this.random.nextInt(30);
        this.quadSize = 0.27F + this.random.nextFloat() * 0.07F;
        this.setAlpha(0.8F);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        this.setAlpha(0.8F * Math.min(1.0F, (1.0F - (float) this.age / this.lifetime) * 1.8F));
    }

    /** Both faces, so it is seen from above whatever the culling. */
    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partial) {
        this.extractRotatedQuad(state, camera, new Quaternionf().rotationY(-this.yaw).rotateX(-Mth.HALF_PI), partial);
        this.extractRotatedQuad(state, camera, new Quaternionf().rotationY(-this.yaw).rotateX(Mth.HALF_PI), partial);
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
            return new SlimeParticle(level, x, y, z, xd, this.sprites);
        }
    }
}
