package com.tsunami.game;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Where the next titan rises (a yaw around the bunker: the titan stands that way, 150 blocks out). The
 * first comes from the town's side if the world planned one; then every titan comes from a new side.
 */
public final class TitanPlan {
    private TitanPlan() {
    }

    public static float direction(ServerLevel level, TsunamiData d, RandomSource r) {
        float yaw;
        if (!Float.isNaN(d.townYaw) && d.tsunamis == 0) {
            yaw = d.townYaw + (r.nextFloat() - 0.5F) * 40.0F;
        } else if (!Float.isNaN(d.townYaw)) {
            // round the town, never twice from the same side
            yaw = d.townYaw + (r.nextFloat() - 0.5F) * 200.0F;
            if (Math.abs(Mth.wrapDegrees(yaw - d.lastYaw)) < 60.0F) {
                yaw += 110.0F;
            }
        } else {
            yaw = r.nextFloat() * 360.0F;
            if (d.tsunamis > 0 && Math.abs(Mth.wrapDegrees(yaw - d.lastYaw)) < 70.0F) {
                yaw += 140.0F;
            }
        }
        yaw = Mth.wrapDegrees(yaw);
        d.lastYaw = yaw;
        return yaw;
    }
}
