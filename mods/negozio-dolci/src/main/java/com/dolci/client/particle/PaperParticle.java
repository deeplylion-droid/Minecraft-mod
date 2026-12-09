package com.dolci.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A banknote or a bit of confetti: it flies up, then flutters down turning. */
public class PaperParticle extends TextureSheetParticle {
    private static final float[][] CONFETTI = {
        {1.0F, 0.35F, 0.6F}, {0.35F, 0.8F, 1.0F}, {1.0F, 0.85F, 0.25F}, {0.5F, 0.95F, 0.4F}, {0.8F, 0.5F, 1.0F}, {1.0F, 0.55F, 0.25F},
    };
    private final float spin;
    private final float flutter;

    protected PaperParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites,
            boolean confetti) {
        super(level, x, y, z, vx, vy, vz);
        pickSprite(sprites);
        xd = vx + (random.nextDouble() - 0.5) * 0.15;
        yd = vy + 0.12 + random.nextDouble() * 0.12;
        zd = vz + (random.nextDouble() - 0.5) * 0.15;
        gravity = 0.35F;
        friction = 0.92F;
        lifetime = 50 + random.nextInt(30);
        quadSize = confetti ? 0.06F + random.nextFloat() * 0.04F : 0.14F + random.nextFloat() * 0.05F;
        spin = (random.nextFloat() - 0.5F) * 0.5F;
        flutter = random.nextFloat() * Mth.TWO_PI;
        roll = random.nextFloat() * Mth.TWO_PI;
        oRoll = roll;
        if (confetti) {
            float[] c = CONFETTI[random.nextInt(CONFETTI.length)];
            setColor(c[0], c[1], c[2]);
        }
    }

    @Override
    public void tick() {
        super.tick();
        oRoll = roll;
        roll += spin;
        if (yd < 0) {
            yd = Math.max(yd, -0.06);
            xd += Mth.sin(age * 0.3F + flutter) * 0.004;
            zd += Mth.cos(age * 0.27F + flutter) * 0.004;
        }
        if (age > lifetime - 10) {
            alpha = (lifetime - age) / 10.0F;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites, boolean confetti) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new PaperParticle(level, x, y, z, vx, vy, vz, sprites, confetti);
        }
    }
}
