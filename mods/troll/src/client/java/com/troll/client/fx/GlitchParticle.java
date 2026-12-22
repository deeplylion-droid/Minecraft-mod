package com.troll.client.fx;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/**
 * The glitch's particles, always bright: corrupted pixels that fly out and then jump about, the
 * invisible king's flat footprints on the ground, and the antivirus' green hexagons.
 */
public final class GlitchParticle {
    private GlitchParticle() {
    }

    private static final double NEAR = 1.3;

    /** A square pixel: thrown out, slowed down, then teleporting by small steps and flickering. */
    public static class Pixel extends SingleQuadParticle {
        private final float baseAlpha;
        private float jump = 0.18F;
        private boolean still;

        Pixel(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, sprites.get(level.getRandom()));
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.friction = 0.82F;
            this.gravity = 0.0F;
            this.hasPhysics = false;
            this.lifetime = 12 + this.random.nextInt(14);
            this.quadSize = 0.035F + this.random.nextFloat() * 0.07F;
            this.baseAlpha = 0.75F + this.random.nextFloat() * 0.25F;
            this.setAlpha(this.baseAlpha);
        }

        public Pixel color(int rgb) {
            this.setColor(((rgb >> 16) & 255) / 255.0F, ((rgb >> 8) & 255) / 255.0F, (rgb & 255) / 255.0F);
            return this;
        }

        public Pixel life(int ticks) {
            this.lifetime = Math.max(2, ticks);
            return this;
        }

        public Pixel size(float s) {
            this.quadSize = s;
            return this;
        }

        /** Stays where it is (only flickers), for pixels that stick to something. */
        public Pixel still() {
            this.still = true;
            this.jump = 0.03F;
            return this;
        }

        @Override
        public void tick() {
            super.tick();
            if (this.removed) {
                return;
            }
            if (this.age % 3 == 0) {
                // a pixel does not glide: it snaps to the next place
                this.x += (this.random.nextFloat() - 0.5F) * this.jump * 2.0F;
                this.y += (this.random.nextFloat() - 0.4F) * this.jump * (this.still ? 1.0F : 2.0F);
                this.z += (this.random.nextFloat() - 0.5F) * this.jump * 2.0F;
                this.xo = this.x;
                this.yo = this.y;
                this.zo = this.z;
            }
            float left = 1.0F - (float) this.age / this.lifetime;
            this.setAlpha(this.random.nextFloat() < 0.18F ? 0.0F : this.baseAlpha * Math.min(1.0F, left * 3.0F));
        }

        /** Never right in front of the eyes: close to the camera a pixel would be a square as big as the screen. */
        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partial) {
            if (camera.position().distanceToSqr(this.x, this.y, this.z) > NEAR * NEAR) {
                super.extract(state, camera, partial);
            }
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }

        @Override
        protected int getLightCoords(float a) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            @Override
            public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z,
                                           double xd, double yd, double zd, RandomSource random) {
                return new Pixel(level, x, y, z, xd, yd, zd, this.sprites);
            }
        }
    }

    /** A footprint: flat on the ground, turned the way he walks ({@code xd} is the yaw), fading slowly. */
    public static class Step extends SingleQuadParticle {
        private final float yaw;
        private final float baseAlpha;

        Step(ClientLevel level, double x, double y, double z, double yaw, SpriteSet sprites) {
            super(level, x, y, z, sprites.get(level.getRandom()));
            this.yaw = (float) yaw;
            this.xd = this.yd = this.zd = 0.0;
            this.gravity = 0.0F;
            this.hasPhysics = false;
            this.lifetime = 90 + this.random.nextInt(20);
            this.quadSize = 0.18F;
            this.baseAlpha = 0.95F;
            this.setAlpha(this.baseAlpha);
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
            float left = 1.0F - (float) this.age / this.lifetime;
            boolean flicker = left < 0.6F && this.random.nextFloat() < 0.12F;
            this.setAlpha(flicker ? 0.15F : this.baseAlpha * Math.min(1.0F, left * 1.6F));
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

        @Override
        protected int getLightCoords(float a) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            @Override
            public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z,
                                           double xd, double yd, double zd, RandomSource random) {
                return new Step(level, x, y, z, xd, this.sprites);
            }
        }
    }

    /** A hexagon of the antivirus: pops up, swells a little and goes out. */
    public static class Shield extends SingleQuadParticle {
        private final float size;

        Shield(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, sprites.get(level.getRandom()));
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.friction = 0.9F;
            this.gravity = 0.0F;
            this.hasPhysics = false;
            this.lifetime = 10 + this.random.nextInt(8);
            this.size = 0.12F + this.random.nextFloat() * 0.1F;
            this.quadSize = this.size;
            this.roll = this.oRoll = this.random.nextInt(6) * Mth.PI / 3.0F;
            this.setAlpha(0.9F);
        }

        @Override
        public void tick() {
            super.tick();
            float t = (float) this.age / this.lifetime;
            this.setAlpha(0.9F * (1.0F - t));
        }

        @Override
        public float getQuadSize(float partial) {
            float t = Mth.clamp((this.age + partial) / this.lifetime, 0.0F, 1.0F);
            return this.size * (0.6F + 0.9F * (1.0F - (1.0F - t) * (1.0F - t)));
        }

        /** Never right in front of the eyes: close to the camera a pixel would be a square as big as the screen. */
        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float partial) {
            if (camera.position().distanceToSqr(this.x, this.y, this.z) > NEAR * NEAR) {
                super.extract(state, camera, partial);
            }
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }

        @Override
        protected int getLightCoords(float a) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        public static class Provider implements ParticleProvider<SimpleParticleType> {
            private final SpriteSet sprites;

            public Provider(SpriteSet sprites) {
                this.sprites = sprites;
            }

            @Override
            public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z,
                                           double xd, double yd, double zd, RandomSource random) {
                return new Shield(level, x, y, z, xd, yd, zd, this.sprites);
            }
        }
    }
}
