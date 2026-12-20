package com.letale.client.particle;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Every particle of the mod, one class with a behaviour per kind: gas that swells and drifts, grit
 * that falls from a ceiling, blue sparks of a charged sky, foam of a rabid animal, green motes of
 * radiation, blood and vomit that splash on the ground, ash of the fallout, and the big puffs of the
 * mushroom cloud (made by {@link com.letale.client.fx.Nukes}, which sets their size and colour).
 */
public class LetaleParticle extends SingleQuadParticle {
    public enum Kind {
        GAS, DUST, SPARK, FOAM, RADIATION, BLOOD, VOMIT, FALLOUT, MUSHROOM, FLY
    }

    private static final FacingCameraMode FLAT = (target, camera, partial) -> target.set(new Quaternionf().rotationX(-Mth.HALF_PI));
    private static final int FULL_BRIGHT = 0xF000F0;
    /** The sprites of each kind, known once the providers are registered. */
    private static final EnumMap<Kind, SpriteSet> SPRITES = new EnumMap<>(Kind.class);

    public static @Nullable SpriteSet sprites(Kind kind) {
        return SPRITES.get(kind);
    }

    /** Adds a particle of the mod straight to the engine, so it can be tinted or shaped (null before the sprites are loaded). */
    public static @Nullable LetaleParticle spawn(Kind kind, double x, double y, double z, double xd, double yd, double zd) {
        Minecraft mc = Minecraft.getInstance();
        SpriteSet s = SPRITES.get(kind);
        if (s == null || mc.level == null) {
            return null;
        }
        LetaleParticle p = new LetaleParticle(kind, mc.level, x, y, z, xd, yd, zd, s);
        mc.particleEngine.add(p);
        return p;
    }

    private final Kind kind;
    private final SpriteSet sprites;
    private float grow;
    private float spin;
    private float baseAlpha = 1.0F;
    private boolean splat;
    private int splatAge;
    /** Mushroom puffs: glowing hot for this many ticks, then cooling to smoke. */
    public int hotTicks;
    public float fromR = 1.0F, fromG = 0.75F, fromB = 0.3F, toR = 0.32F, toG = 0.3F, toB = 0.29F;
    /** Moved, sized, coloured and faded by whoever made it (the puffs of a mushroom cloud), not by itself. */
    private boolean managed;
    /** Glowing: drawn at full brightness. */
    private boolean glow;
    /** A fly circles round where it was born. */
    private double homeX, homeY, homeZ;
    private float orbit;

    public LetaleParticle(Kind kind, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.kind = kind;
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        RandomSource r = this.random;
        this.roll = this.oRoll = r.nextFloat() * Mth.TWO_PI;
        switch (kind) {
            case GAS -> {
                // (the pocket of gas makes dozens every tick: thin wisps, or the air turns to a wall of green)
                this.gravity = -0.004F;
                this.friction = 0.94F;
                this.lifetime = 70 + r.nextInt(40);
                this.quadSize = 0.3F + r.nextFloat() * 0.25F;
                this.grow = 1.008F;
                this.spin = (r.nextFloat() - 0.5F) * 0.03F;
                this.baseAlpha = 0.42F;
                this.hasPhysics = true;
            }
            case DUST -> {
                this.gravity = 0.45F;
                this.friction = 0.96F;
                this.lifetime = 30 + r.nextInt(30);
                this.quadSize = 0.035F + r.nextFloat() * 0.04F;
                float g = 0.55F + r.nextFloat() * 0.25F;
                this.setColor(g, g * 0.95F, g * 0.88F);
            }
            case SPARK -> {
                this.gravity = 0.0F;
                this.friction = 0.82F;
                this.lifetime = 6 + r.nextInt(8);
                this.quadSize = 0.05F + r.nextFloat() * 0.06F;
                this.hasPhysics = false;
            }
            case FOAM -> {
                this.gravity = 0.25F;
                this.friction = 0.9F;
                this.lifetime = 18 + r.nextInt(14);
                this.quadSize = 0.04F + r.nextFloat() * 0.05F;
            }
            case RADIATION -> {
                this.gravity = -0.01F;
                this.friction = 0.92F;
                this.lifetime = 40 + r.nextInt(50);
                this.quadSize = 0.05F + r.nextFloat() * 0.08F;
                this.baseAlpha = 0.85F;
                this.spin = (r.nextFloat() - 0.5F) * 0.15F;
                this.hasPhysics = false;
            }
            case BLOOD, VOMIT -> {
                this.gravity = 1.0F;
                this.friction = 0.985F;
                this.lifetime = 60 + r.nextInt(40);
                this.quadSize = kind == Kind.BLOOD ? 0.05F + r.nextFloat() * 0.05F : 0.07F + r.nextFloat() * 0.07F;
                this.baseAlpha = 0.95F;
                this.setSize(0.05F, 0.05F);
            }
            case FALLOUT -> {
                this.gravity = 0.02F;
                this.friction = 0.98F;
                this.lifetime = 160 + r.nextInt(140);
                this.quadSize = 0.05F + r.nextFloat() * 0.06F;
                this.spin = (r.nextFloat() - 0.5F) * 0.12F;
                float g = 0.3F + r.nextFloat() * 0.25F;
                this.setColor(g, g, g * 0.95F);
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
            case MUSHROOM -> {
                this.gravity = 0.0F;
                this.friction = 0.95F;
                this.lifetime = 240 + r.nextInt(160);
                this.quadSize = 2.5F;
                this.grow = 1.004F;
                this.spin = (r.nextFloat() - 0.5F) * 0.01F;
                this.hasPhysics = false;
                this.hotTicks = 30;
            }
        }
        this.setAlpha(this.alphaAt(0));
    }

    private float alphaAt(int age) {
        float t = (float) age / Math.max(1, this.lifetime);
        return switch (this.kind) {
            case GAS -> this.baseAlpha * Math.min(1.0F, t * 6.0F) * (t > 0.6F ? 1.0F - (t - 0.6F) / 0.4F : 1.0F);
            case RADIATION -> this.baseAlpha * (0.6F + 0.4F * Mth.sin(age * 0.7F + this.roll * 5.0F)) * (t > 0.7F ? 1.0F - (t - 0.7F) / 0.3F : 1.0F);
            case FALLOUT -> t > 0.8F ? 1.0F - (t - 0.8F) / 0.2F : 1.0F;
            case MUSHROOM -> Math.min(1.0F, t * 12.0F) * (t > 0.75F ? 1.0F - (t - 0.75F) / 0.25F : 1.0F) * 0.92F;
            default -> this.baseAlpha;
        };
    }

    /** Big puffs: size, a slow growth per tick and how long they live are given by who makes them. */
    public LetaleParticle shape(float size, float growth, int lifetime) {
        this.quadSize = size;
        this.grow = growth;
        this.lifetime = lifetime;
        return this;
    }

    public LetaleParticle hot(int ticks, float r, float g, float b) {
        this.hotTicks = ticks;
        this.fromR = r;
        this.fromG = g;
        this.fromB = b;
        this.setColor(r, g, b);
        return this;
    }

    public LetaleParticle tint(float r, float g, float b) {
        this.setColor(r, g, b);
        return this;
    }

    /** From now on the puff stays where {@link #place} puts it, and lives until it is removed. */
    public LetaleParticle managed() {
        this.managed = true;
        this.lifetime = Integer.MAX_VALUE;
        this.xd = this.yd = this.zd = 0.0;
        this.grow = 1.0F;
        return this;
    }

    /** One tick of a managed puff: where it is, how big, how visible, its colour and whether it glows. */
    public void place(double x, double y, double z, float size, float alpha, float r, float g, float b, boolean glow) {
        this.setPos(x, y, z);
        this.quadSize = size;
        this.setColor(r, g, b);
        this.glow = glow;
        this.setAlpha(Mth.clamp(alpha, 0.0F, 1.0F) * this.awayFromCamera());
    }

    /** Big puffs are kept on screen while any part of them is in view, not only their centre. */
    public boolean big() {
        return this.kind == Kind.GAS || this.kind == Kind.MUSHROOM || this.kind == Kind.DUST;
    }

    public float cullRadius() {
        return this.quadSize * 1.45F;
    }

    @Override
    public FacingCameraMode getFacingCameraMode() {
        return this.splat ? FLAT : FacingCameraMode.LOOKAT_XYZ;
    }

    @Override
    public void tick() {
        if (this.splat) {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (++this.splatAge > 100) {
                this.remove();
            }
            this.setAlpha(this.splatAge < 70 ? 0.9F : 0.9F * (1.0F - (this.splatAge - 70) / 30.0F));
            return;
        }
        super.tick();
        this.oRoll = this.roll;
        this.roll += this.spin;
        if (this.managed) {
            return;
        }
        if (this.grow != 0.0F) {
            this.quadSize *= this.grow;
        }
        switch (this.kind) {
            case FALLOUT -> this.xd += Mth.sin(this.age * 0.08F + this.spin * 40.0F) * 0.0015F;
            case SPARK -> {
                this.xd += (this.random.nextFloat() - 0.5F) * 0.06F;
                this.yd += (this.random.nextFloat() - 0.5F) * 0.06F;
                this.zd += (this.random.nextFloat() - 0.5F) * 0.06F;
            }
            case FLY -> {
                // round and round, with sudden turns
                this.orbit += 0.45F + (this.random.nextFloat() - 0.5F) * 0.5F;
                double r = 0.25 + 0.1 * Mth.sin(this.age * 0.3F);
                double tx = this.homeX + Math.cos(this.orbit) * r;
                double ty = this.homeY + Mth.sin(this.age * 0.21F) * 0.12;
                double tz = this.homeZ + Math.sin(this.orbit) * r;
                this.xd = (tx - this.x) * 0.5 + (this.random.nextFloat() - 0.5F) * 0.03F;
                this.yd = (ty - this.y) * 0.5 + (this.random.nextFloat() - 0.5F) * 0.03F;
                this.zd = (tz - this.z) * 0.5 + (this.random.nextFloat() - 0.5F) * 0.03F;
            }
            case MUSHROOM -> {
                float k = Mth.clamp((float) this.age / Math.max(1, this.hotTicks * 2), 0.0F, 1.0F);
                this.setColor(Mth.lerp(k, this.fromR, this.toR), Mth.lerp(k, this.fromG, this.toG), Mth.lerp(k, this.fromB, this.toB));
            }
            case BLOOD, VOMIT -> {
                if (this.onGround && !this.removed) {
                    this.splat = true;
                    this.y += 0.01;
                    this.yo = this.y;
                    this.quadSize *= 2.4F;
                    this.setSprite(this.sprites.get(this.random));
                }
            }
            default -> {
            }
        }
        if (this.kind != Kind.BLOOD && this.kind != Kind.VOMIT) {
            this.setAlpha(this.alphaAt(this.age) * this.awayFromCamera());
        }
    }

    /**
     * The big puffs (gas, dust, the mushroom cloud) fade out as they reach the camera: a quad that big
     * right in front of the eyes would be a flat wall of colour.
     */
    private float awayFromCamera() {
        if (this.kind != Kind.GAS && this.kind != Kind.MUSHROOM && this.kind != Kind.DUST) {
            return 1.0F;
        }
        net.minecraft.world.phys.Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        double d = Math.sqrt(cam.distanceToSqr(this.x, this.y, this.z));
        float size = Math.max(0.15F, this.quadSize);
        return (float) Mth.clamp((d - size * 0.7) / (size * 1.3), 0.0, 1.0);
    }

    @Override
    protected int getLightCoords(float partial) {
        if (this.glow || this.kind == Kind.SPARK || this.kind == Kind.RADIATION || this.kind == Kind.MUSHROOM && !this.managed && this.age < this.hotTicks) {
            return FULL_BRIGHT;
        }
        return super.getLightCoords(partial);
    }

    @Override
    protected Layer getLayer() {
        return switch (this.kind) {
            case GAS, RADIATION, MUSHROOM, FALLOUT, BLOOD, VOMIT -> Layer.TRANSLUCENT;
            default -> Layer.OPAQUE;
        };
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final Kind kind;
        private final SpriteSet sprites;

        public Provider(Kind kind, SpriteSet sprites) {
            this.kind = kind;
            this.sprites = sprites;
            SPRITES.put(kind, sprites);
        }

        public SpriteSet sprites() {
            return this.sprites;
        }

        @Override
        public @Nullable Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd,
                                                 double zd, RandomSource random) {
            // the pocket of gas (an area cloud) asks for one per square block every tick: one in five is plenty
            if (this.kind == Kind.GAS && random.nextInt(5) != 0) {
                return null;
            }
            return new LetaleParticle(this.kind, level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
