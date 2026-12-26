package com.soldi.client.particle;

import java.util.function.Supplier;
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

/**
 * Money in the air: a banknote that flutters down or a coin that spins and bounces; or, with a target, money that
 * flies on an arc from one person to the other.
 */
public class MoneyParticle extends SingleQuadParticle {
    private static SpriteSet notes;
    private static SpriteSet coins;

    private final boolean coin;
    private final SpriteSet sprites;
    private final float phase;
    private @Nullable Supplier<Vec3> target;
    private Vec3 from = Vec3.ZERO;
    private float arc;
    private int wait;

    MoneyParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, boolean coin, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.coin = coin;
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.gravity = coin ? 0.9F : 0.3F;
        this.friction = coin ? 0.98F : 0.9F;
        this.lifetime = coin ? 40 + random.nextInt(20) : 60 + random.nextInt(40);
        this.quadSize = coin ? 0.09F + random.nextFloat() * 0.02F : 0.13F + random.nextFloat() * 0.04F;
        this.phase = random.nextFloat() * Mth.TWO_PI;
        this.roll = coin ? 0.0F : random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.hasPhysics = true;
    }

    /** Money that goes from {@code from} to where {@code target} is, in {@code ticks} ticks, after {@code wait}. */
    public static void fly(Vec3 from, Supplier<Vec3> target, int ticks, int wait, boolean coin) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || notes == null || coins == null) {
            return;
        }
        RandomSource random = mc.level.getRandom();
        Vec3 at = from.add((random.nextDouble() - 0.5) * 0.4, (random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.5) * 0.4);
        MoneyParticle p = new MoneyParticle(mc.level, at.x, at.y, at.z, 0.0, 0.0, 0.0, coin ? coins : notes, coin, random);
        p.target = target;
        p.from = at;
        p.arc = 0.5F + random.nextFloat() * 0.6F;
        p.lifetime = ticks + wait;
        p.wait = wait;
        p.hasPhysics = false;
        p.gravity = 0.0F;
        if (wait > 0) {
            p.setAlpha(0.0F);
        }
        mc.particleEngine.add(p);
    }

    @Override
    public void tick() {
        if (this.target != null) {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            this.oRoll = this.roll;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            if (this.age <= this.wait) {
                return;
            }
            this.setAlpha(1.0F);
            float t = (this.age - this.wait) / (float) Math.max(1, this.lifetime - this.wait);
            Vec3 to = this.target.get();
            Vec3 at = this.from.lerp(to, t * t * (3.0F - 2.0F * t)).add(0.0, Mth.sin(t * Mth.PI) * this.arc, 0.0);
            this.setPos(at.x, at.y, at.z);
            if (!this.coin) {
                this.roll += 0.25F;
            }
            this.spin();
            return;
        }
        super.tick();
        this.oRoll = this.roll;
        if (this.coin) {
            if (!this.onGround) {
                this.spin();
            } else {
                this.xd *= 0.6;
                this.zd *= 0.6;
            }
        } else if (!this.onGround) {
            // like paper: never fast, swinging
            this.yd = Math.max(this.yd, -0.07);
            float t = this.age * 0.25F + this.phase;
            this.xd += Mth.cos(t) * 0.025F;
            this.zd += Mth.sin(t * 0.8F) * 0.025F;
            this.roll += Mth.sin(t) * 0.22F;
            this.spin();
        } else {
            this.xd *= 0.5;
            this.zd *= 0.5;
        }
        float k = this.age / (float) this.lifetime;
        this.setAlpha(k < 0.8F ? 1.0F : 1.0F - (k - 0.8F) / 0.2F);
    }

    /** The next picture of the turn (four of them). */
    private void spin() {
        int frame = Math.floorMod(this.age / (this.coin ? 2 : 4) + (int) (this.phase * 4.0F), 4);
        this.setSprite(this.sprites.get(frame, 3));
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final boolean coin;

        public Provider(SpriteSet sprites, boolean coin) {
            this.sprites = sprites;
            this.coin = coin;
            if (coin) {
                coins = sprites;
            } else {
                notes = sprites;
            }
        }

        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                       RandomSource random) {
            return new MoneyParticle(level, x, y, z, xd, yd, zd, this.sprites, this.coin, random);
        }
    }
}
