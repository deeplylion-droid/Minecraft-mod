package com.ondate.game;

import com.ondate.ModSounds;
import com.ondate.net.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;

/** The ground trembling under the giants: a heavy step heard far, a puff of dust, the screens of the players nearby shaking. */
public final class Quakes {
    private Quakes() {
    }

    public static void step(ServerLevel level, Mob mob, boolean boss) {
        double size = Math.max(mob.getBbWidth(), mob.getBbHeight() * 0.6);
        float volume = (float) Math.min(4.0, 0.8 + size * 0.35) * (boss ? 1.5F : 1.0F);
        float pitch = (float) Math.max(0.5, 1.1 - size * 0.06) + level.getRandom().nextFloat() * 0.1F;
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), ModSounds.GIANT_STEP, SoundSource.HOSTILE, volume, pitch);
        BlockPos below = BlockPos.containing(mob.getX(), mob.getY() - 0.2, mob.getZ());
        BlockState ground = level.getBlockState(below);
        if (!ground.isAir()) {
            // the steps of the big ones are seen from the bunker even when they are still far (normal particles: 32 blocks)
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), size >= 4.0, false, mob.getX(), mob.getY() + 0.1, mob.getZ(),
                    (int) Math.min(40, 6 + size * 4), mob.getBbWidth() * 0.5, 0.05, mob.getBbWidth() * 0.5, 0.15);
        }
        double range = Math.min(64.0, 14.0 + size * 5.0) * (boss ? 1.4 : 1.0);
        for (ServerPlayer p : level.players()) {
            double d = p.distanceTo(mob);
            if (d < range && !p.isSpectator()) {
                float strength = (float) ((1.0 - d / range) * Math.min(1.0, 0.25 + size * 0.08)) * (boss ? 1.3F : 1.0F);
                if (strength > 0.04F) {
                    Fx.to(p, Fx.SHAKE, boss ? 9 : 6, Math.min(1.0F, strength), "");
                }
            }
        }
    }

    /** A bigger tremor (the boss arriving, the boss falling): also the ones watching as spectators feel it. */
    public static void rumble(ServerLevel level, double x, double y, double z, double range, float strength, int ticks) {
        for (ServerPlayer p : level.players()) {
            double d = Math.sqrt(p.distanceToSqr(x, y, z));
            if (d < range) {
                Fx.to(p, Fx.SHAKE, ticks, (float) (strength * (1.0 - d / range * 0.7)), "");
            }
        }
    }
}
