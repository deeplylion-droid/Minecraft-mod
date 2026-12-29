package com.catena.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/** Sparks of iron on stone, links that fly away and bounce, green wisps, flies. */
public class CatenaParticle extends SingleQuadParticle {
    public enum Kind {
        SPARK, LINK, STINK, FLY
    }

    private static final int FULL_BRIGHT = 0xF000F0;

    private final Kind kind;
    private final SpriteSet sprites;
    private float spin;
    private double homeX, homeY, homeZ;
    private float orbit;

    public CatenaParticle(Kind kind, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.kind = kind;
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        RandomSource r = this.random;
        switch (kind) {
            case SPARK -> {
                this.gravity = 0.5F;
                this.friction = 0.94F;
                this.lifetime = 7 + r.nextInt(9);
                this.quadSize = 0.03F + r.nextFloat() * 0.035F;
                this.hasPhysics = true;
            }
            case LINK -> {
                this.gravity = 0.85F;
                this.friction = 0.985F;
                this.lifetime = 50 + r.nextInt(40);
                this.quadSize = 0.085F + r.nextFloat() * 0.03F;
                this.spin = (r.nextFloat() - 0.5F) * 0.9F;
                this.roll = this.oRoll = r.nextFloat() * Mth.TWO_PI;
                this.hasPhysics = true;
            }
            case STINK -> {
                this.gravity = -0.02F;
                this.friction = 0.93F;
                this.lifetime = 40 + r.nextInt(30);
                this.quadSize = 0.14F + r.nextFloat() * 0.16F;
                this.spin = (r.nextFloat() - 0.5F) * 0.05F;
                this.setColor(0.72F, 0.8F, 0.3F);
                this.hasPhysics = false;
            }
            case FLY -> {
                this.gravity = 0.0F;
                this.friction = 0.6F;
                this.lifetime = 40 + r.nextInt(40);
                this.quadSize = 0.035F + r.nextFloat() * 0.015F;
                this.hasPhysics = false;
                this.homeX = x;
                this.homeY = y;
                this.homeZ = z;
                this.orbit = r.nextFloat() * Mth.TWO_PI;
                this.setColor(0.08F, 0.08F, 0.1F);
            }
        }
        this.setAlpha(this.alphaNow());
    }

    private float alphaNow() {
        float t = (float) this.age / Math.max(1, this.lifetime);
        float a = switch (this.kind) {
            case STINK -> 0.38F * Math.min(1.0F, t * 6.0F) * (t > 0.6F ? 1.0F - (t - 0.6F) / 0.4F : 1.0F);
            case LINK -> t > 0.8F ? 1.0F - (t - 0.8F) / 0.2F : 1.0F;
            default -> 1.0F;
        };
        // close to the eyes a particle fills the screen: it fades
        var camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        double d = camera.distanceTo(new net.minecraft.world.phys.Vec3(this.x, this.y, this.z));
        float near = this.kind == Kind.STINK ? 1.6F : 0.7F;
        return a * (float) Mth.clamp((d - near * 0.5F) / near, 0.0, 1.0);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        if (this.kind == Kind.FLY) {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            float t = this.age * 0.55F + this.orbit;
            this.setPos(this.homeX + Mth.sin(t) * 0.35 + Mth.sin(t * 2.7F) * 0.1, this.homeY + Mth.sin(t * 1.7F) * 0.16, this.homeZ + Mth.cos(t * 0.9F) * 0.35);
            this.setSprite(this.sprites.get(this.age & 1, 1));
            this.setAlpha(this.alphaNow());
            return;
        }
        double fall = this.yd;
        super.tick();
        if (this.kind == Kind.LINK && this.onGround) {
            if (fall < -0.12) {
                this.yd = -fall * 0.35;
                this.onGround = false;
            } else {
                this.spin = 0.0F;
            }
        }
        if (this.kind == Kind.STINK) {
            this.quadSize *= 1.008F;
        }
        this.roll += this.spin;
        this.setAlpha(this.alphaNow());
    }

    @Override
    protected int getLightCoords(float partial) {
        return this.kind == Kind.SPARK ? FULL_BRIGHT : super.getLightCoords(partial);
    }

    @Override
    protected Layer getLayer() {
        return this.kind == Kind.SPARK || this.kind == Kind.FLY ? Layer.OPAQUE : Layer.TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override
        public @Nullable Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                                 RandomSource random) {
            return new CatenaParticle(this.kind, level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
