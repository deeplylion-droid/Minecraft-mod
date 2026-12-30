package com.canta.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

/** A tomato from the audience: it flies in an arc to a point (the "speed" it is made with is how far that point is) and bursts there. */
public class TomatoParticle extends SingleQuadParticle {
    /** Ticks in the air. */
    public static final int FLIGHT = 13;
    private static final double PULL = 0.045;
    /** Nearer than this to the eyes it is not drawn. */
    private static final double NEAR = 1.1;

    private final float spin;

    TomatoParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = dx / FLIGHT;
        this.zd = dz / FLIGHT;
        // each tick it moves and then falls a little faster: after FLIGHT ticks it has lost PULL * FLIGHT * (FLIGHT - 1) / 2
        this.yd = dy / FLIGHT + PULL * (FLIGHT - 1) / 2.0;
        this.hasPhysics = false;
        this.lifetime = FLIGHT;
        this.quadSize = 0.17F;
        this.spin = (this.random.nextBoolean() ? 1.0F : -1.0F) * (0.3F + this.random.nextFloat() * 0.25F);
        this.setAlpha(0.0F);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.oRoll = this.roll;
        if (this.age++ >= this.lifetime) {
            this.burst();
            this.remove();
            return;
        }
        this.x += this.xd;
        this.y += this.yd;
        this.z += this.zd;
        this.yd -= PULL;
        this.roll += this.spin;
        boolean near = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(this.x, this.y, this.z) < NEAR * NEAR;
        this.setAlpha(near ? 0.0F : 1.0F);
    }

    private void burst() {
        ItemParticleOption red = new ItemParticleOption(ParticleTypes.ITEM, new ItemStackTemplate(Items.BEETROOT));
        if (Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(this.x, this.y, this.z) > NEAR * NEAR) {
            for (int i = 0; i < 9; i++) {
                this.level.addParticle(red, this.x, this.y, this.z, (this.random.nextDouble() - 0.5) * 0.24, this.random.nextDouble() * 0.2, (this.random.nextDouble() - 0.5) * 0.24);
            }
        }
        this.level.playLocalSound(this.x, this.y, this.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.7F, 1.1F + this.random.nextFloat() * 0.5F, false);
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
            return new TomatoParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
