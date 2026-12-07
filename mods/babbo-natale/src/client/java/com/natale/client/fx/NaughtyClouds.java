package com.natale.client.fx;

import com.natale.ModParticles;
import com.natale.client.particle.StinkParticle;
import com.natale.role.ModData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Elves on Santa's naughty list walk under their own little storm cloud: dark puffs over the head that
 * follow them, rain falling on the hat and, now and then, a tiny flash of lightning.
 */
public final class NaughtyClouds {
    private NaughtyClouds() {
    }

    private static final double RANGE = 64.0;

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        RandomSource r = mc.level.getRandom();
        long now = mc.level.getGameTime();
        for (Player p : mc.level.players()) {
            if (p.isInvisible() || p.isSpectator() || p.distanceToSqr(mc.player) > RANGE * RANGE || !ModData.naughty(p)) {
                continue;
            }
            // the cloud is drawn a little ahead of where the elf is going, so it keeps up. The motion is what
            // the elf really moved in the last tick: the delta movement of the other players on this client is
            // only what the last push packet said (a fart, a spank) and never goes back to zero, so the puffs
            // drifted away blocks from the head. A jump (teleport) counts as standing still; the sleigh at full
            // speed (about 1 block a tick) does not.
            Vec3 v = p.position().subtract(p.xo, p.yo, p.zo);
            if (v.lengthSqr() > 1.5 * 1.5) {
                v = Vec3.ZERO;
            }
            Vec3 c = p.position().add(v.x * 2.0, p.getBbHeight() + 0.75, v.z * 2.0);
            boolean me = p == mc.player && mc.options.getCameraType().isFirstPerson();
            for (int i = 0; i < 2; i++) {
                double a = r.nextDouble() * Math.PI * 2.0;
                double d = r.nextDouble() * 0.42;
                Particle q = FxClient.spawn(ModParticles.STINK, c.x + Math.cos(a) * d, c.y + (r.nextDouble() - 0.5) * 0.18, c.z + Math.sin(a) * d,
                        v.x * 0.9, 0.0, v.z * 0.9);
                if (q instanceof StinkParticle s) {
                    float g = 0.22F + r.nextFloat() * 0.12F;
                    s.setColor(g, g, g + 0.05F);
                    s.maxAlpha = 0.9F;
                    s.shape(0.42F, 14 + r.nextInt(8));
                }
            }
            // rain, but not on your own head in first person: drops falling half a block from the eyes fill the
            // screen with big blue squares (the cloud is still there when you look up)
            if (now % 2 == 0 && !me) {
                double a = r.nextDouble() * Math.PI * 2.0;
                double d = r.nextDouble() * 0.38;
                FxClient.spawn(ParticleTypes.FALLING_WATER, c.x + Math.cos(a) * d, c.y - 0.2, c.z + Math.sin(a) * d, 0.0, 0.0, 0.0);
            }
            // lightning, now and then (not right over your own eyes either)
            if (r.nextInt(90) == 0 && !me) {
                for (int i = 0; i < 5; i++) {
                    FxClient.tinted(ModParticles.GLITTER, i % 2 == 0 ? 0xFFF6A0 : 0xFFFFFF, c.x + (r.nextDouble() - 0.5) * 0.3, c.y - 0.15 - i * 0.12,
                            c.z + (r.nextDouble() - 0.5) * 0.3, 0.0, 0.0, 0.0);
                }
            }
        }
    }
}
