package com.naufraghi.client.particle;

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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A streak of wind-driven rain: a long thin quad lying along the way it flies and turned towards
 * the camera, so the gale draws lines across the view whatever way one looks.
 */
public class WindStreakParticle extends SingleQuadParticle {
    private final Vector3f along = new Vector3f();
    private final Vector3f up = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private final Matrix3f basis = new Matrix3f();

    WindStreakParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.0F;
        this.friction = 1.0F;
        this.hasPhysics = true;
        this.lifetime = 9 + this.random.nextInt(9);
        this.quadSize = 0.55F + this.random.nextFloat() * 0.75F;
        float g = 0.78F + this.random.nextFloat() * 0.2F;
        this.setColor(g, g, Math.min(1.0F, g + 0.05F));
        this.alpha = 0.0F;
    }

    @Override
    public void tick() {
        double vx = this.xd;
        double vz = this.zd;
        super.tick();
        // it does not slide along walls: what the wind throws at a wall ends there
        if (this.onGround || Math.abs(this.xd) < Math.abs(vx) * 0.5 || Math.abs(this.zd) < Math.abs(vz) * 0.5) {
            this.remove();
            return;
        }
        float t = (float) this.age / this.lifetime;
        this.alpha = 0.55F * Mth.sin(Mth.PI * Mth.clamp(t, 0.0F, 1.0F));
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partial) {
        Vec3 cam = camera.position();
        float x = (float) (Mth.lerp(partial, this.xo, this.x) - cam.x());
        float y = (float) (Mth.lerp(partial, this.yo, this.y) - cam.y());
        float z = (float) (Mth.lerp(partial, this.zo, this.z) - cam.z());
        this.along.set((float) this.xd, (float) this.yd, (float) this.zd);
        if (this.along.lengthSquared() < 1.0E-8F) {
            super.extract(state, camera, partial);
            return;
        }
        this.along.normalize();
        // towards the camera, without the part along the streak
        this.normal.set(-x, -y, -z);
        float d = this.normal.dot(this.along);
        this.normal.sub(this.along.x * d, this.along.y * d, this.along.z * d);
        if (this.normal.lengthSquared() < 1.0E-6F) {
            // seen end-on: nothing to draw
            return;
        }
        this.normal.normalize();
        this.normal.cross(this.along, this.up);
        this.basis.set(this.along, this.up, this.normal);
        Quaternionf rotation = new Quaternionf().setFromNormalized(this.basis);
        this.extractRotatedQuad(state, rotation, x, y, z, partial);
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
            return new WindStreakParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
