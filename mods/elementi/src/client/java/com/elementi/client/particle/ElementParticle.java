package com.elementi.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The dust of the elements: embers, steam, drops, clods and blades, breaths of air, sparks, gas, flies. */
public class ElementParticle extends SingleQuadParticle {
    public enum Kind {
        EMBER, STEAM, DROP, CLOD, PUFF, SPARK, GAS, FLY
    }

    private static final int FULL_BRIGHT = 0xF000F0;

    private final Kind kind;
    private final SpriteSet sprites;
    private float spin;
    private float grow = 1.0F;
    private double homeX, homeY, homeZ;
    private float orbit;

    public ElementParticle(Kind kind, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.kind = kind;
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        RandomSource r = this.random;
        switch (kind) {
            case EMBER -> {
                this.gravity = -0.05F;
                this.friction = 0.94F;
                this.lifetime = 14 + r.nextInt(18);
                this.quadSize = 0.045F + r.nextFloat() * 0.05F;
                this.hasPhysics = false;
            }
            case STEAM -> {
                this.gravity = -0.06F;
                this.friction = 0.92F;
                this.lifetime = 18 + r.nextInt(16);
                this.quadSize = 0.12F + r.nextFloat() * 0.12F;
                this.grow = 1.03F;
                this.roll = this.oRoll = r.nextFloat() * Mth.TWO_PI;
                this.hasPhysics = false;
            }
            case DROP -> {
                this.gravity = 0.75F;
                this.friction = 0.98F;
                this.lifetime = 16 + r.nextInt(14);
                this.quadSize = 0.045F + r.nextFloat() * 0.04F;
                this.hasPhysics = true;
            }
            case CLOD -> {
                this.gravity = 0.8F;
                this.friction = 0.98F;
                this.lifetime = 26 + r.nextInt(20);
                this.quadSize = 0.05F + r.nextFloat() * 0.05F;
                this.spin = (r.nextFloat() - 0.5F) * 0.5F;
                this.hasPhysics = true;
            }
            case PUFF -> {
                this.gravity = -0.01F;
                this.friction = 0.9F;
                this.lifetime = 12 + r.nextInt(12);
                this.quadSize = 0.12F + r.nextFloat() * 0.13F;
                this.grow = 1.045F;
                this.spin = (r.nextFloat() - 0.5F) * 0.2F;
                this.hasPhysics = false;
            }
            case SPARK -> {
                this.gravity = 0.25F;
                this.friction = 0.9F;
                this.lifetime = 4 + r.nextInt(7);
                this.quadSize = 0.06F + r.nextFloat() * 0.07F;
                this.roll = this.oRoll = r.nextInt(4) * Mth.HALF_PI;
                this.hasPhysics = false;
            }
            case GAS -> {
                this.gravity = -0.008F;
                this.friction = 0.94F;
                this.lifetime = 26 + r.nextInt(26);
                this.quadSize = 0.24F + r.nextFloat() * 0.26F;
                this.grow = 1.012F;
                this.spin = (r.nextFloat() - 0.5F) * 0.05F;
                this.roll = this.oRoll = r.nextFloat() * Mth.TWO_PI;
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
        this.frame();
        this.setAlpha(this.alphaNow());
    }

    /** Steam, breath and gas go from dense to thin, in order. */
    private void frame() {
        if (this.kind == Kind.STEAM || this.kind == Kind.PUFF || this.kind == Kind.GAS) {
            this.setSprite(this.sprites.get(Math.min(this.age, this.lifetime), this.lifetime));
        } else if (this.kind == Kind.SPARK) {
            this.setSprite(this.sprites.get(this.random.nextInt(3), 2));
        }
    }

    private float alphaNow() {
        float t = (float) this.age / Math.max(1, this.lifetime);
        float a = switch (this.kind) {
            case GAS -> 0.62F * Math.min(1.0F, t * 7.0F) * (t > 0.6F ? 1.0F - (t - 0.6F) / 0.4F : 1.0F);
            case STEAM -> 0.75F * Math.min(1.0F, t * 8.0F) * (t > 0.5F ? 1.0F - (t - 0.5F) / 0.5F : 1.0F);
            case PUFF -> 0.8F * (1.0F - t * t);
            case EMBER, CLOD, DROP -> t > 0.75F ? 1.0F - (t - 0.75F) / 0.25F : 1.0F;
            default -> 1.0F;
        };
        // close to the eyes a particle fills the screen: it fades
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        double d = camera.distanceTo(new Vec3(this.x, this.y, this.z));
        float near = switch (this.kind) {
            case GAS, STEAM, PUFF -> 1.7F;
            default -> 0.8F;
        };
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
        super.tick();
        if (this.kind == Kind.CLOD && this.onGround) {
            this.spin = 0.0F;
        }
        if (this.kind == Kind.EMBER) {
            this.xd += (this.random.nextDouble() - 0.5) * 0.012;
            this.zd += (this.random.nextDouble() - 0.5) * 0.012;
        }
        this.quadSize *= this.grow;
        this.roll += this.spin;
        this.frame();
        this.setAlpha(this.alphaNow());
    }

    @Override
    protected int getLightCoords(float partial) {
        return this.kind == Kind.EMBER || this.kind == Kind.SPARK ? FULL_BRIGHT : super.getLightCoords(partial);
    }

    @Override
    protected Layer getLayer() {
        return switch (this.kind) {
            case FLY, CLOD -> Layer.OPAQUE;
            default -> Layer.TRANSLUCENT;
        };
    }

    public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override
        public @Nullable Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                                 RandomSource random) {
            return new ElementParticle(this.kind, level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
