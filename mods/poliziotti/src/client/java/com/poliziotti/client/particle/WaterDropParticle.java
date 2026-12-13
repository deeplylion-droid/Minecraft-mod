package com.poliziotti.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * A drop of the water pistol's jet (spray where it hits, drops falling off it, the end breaking up): flies,
 * slows down and falls; it bursts into a splash on the first block it meets.
 */
public class WaterDropParticle extends SingleQuadParticle {
    /** No drops closer than this to the camera (blocks). */
    private static final double CAMERA_GAP = 1.3;
    /**
     * Drops this much farther than {@link #CAMERA_GAP} fade in: in first person the drops falling off the start of
     * the jet were big see-through bubbles on the screen.
     */
    private static final double NEAR_FADE = 1.7;

    private final float size;

    WaterDropParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = 0.35F;
        this.friction = 0.96F;
        this.lifetime = 11 + this.random.nextInt(5);
        this.size = 0.035F + this.random.nextFloat() * 0.035F;
        this.quadSize = this.size;
        float b = this.random.nextFloat() * 0.15F;
        this.setColor(0.5F + b, 0.76F + b * 0.5F, 1.0F);
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        float near = (float) Math.max(0.0, Math.min(1.0, (Math.sqrt(cam.distanceToSqr(x, y, z)) - CAMERA_GAP) / NEAR_FADE));
        this.setAlpha(0.9F * near);
        this.setSize(0.06F, 0.06F);
    }

    @Override
    public void tick() {
        double sx = this.xd;
        double sz = this.zd;
        super.tick();
        if (this.removed) {
            return;
        }
        boolean wall = (sx != 0.0 && this.xd == 0.0) || (sz != 0.0 && this.zd == 0.0);
        if (this.onGround || wall) {
            if (this.random.nextInt(3) == 0) {
                this.level.addParticle(ParticleTypes.SPLASH, this.x, this.y + 0.05, this.z, 0.0, 0.0, 0.0);
            }
            this.remove();
            return;
        }
        float t = (float) this.age / this.lifetime;
        this.quadSize = this.size * (1.0F + 0.4F * t);
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        double d = Math.sqrt(cam.distanceToSqr(this.x, this.y, this.z));
        float near = (float) Math.max(0.0, Math.min(1.0, (d - CAMERA_GAP) / NEAR_FADE));
        this.setAlpha((t < 0.7F ? 0.9F : 0.9F * (1.0F - (t - 0.7F) / 0.3F)) * near);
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
            // not right in front of the eyes: in first person the jet starts half a block away, and a drop there
            // would be a big flat blob on the screen
            Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
            if (cam.distanceToSqr(x, y, z) < CAMERA_GAP * CAMERA_GAP) {
                return null;
            }
            return new WaterDropParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
