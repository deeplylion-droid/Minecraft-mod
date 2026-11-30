package com.naufraghi.client.raft;

import com.naufraghi.net.Net;
import net.minecraft.util.Mth;

/** The wind and current as the server last told us (smoothed). */
public final class ClientSea {
    private ClientSea() {
    }

    private static float windAngle;
    private static float targetAngle;
    private static float strength = 0.5F;
    private static float targetStrength = 0.5F;
    private static float currentAngle;

    public static void receive(Net.SeaState s) {
        targetAngle = s.windAngle();
        targetStrength = s.windStrength();
        currentAngle = s.currentAngle();
    }

    public static void tick() {
        windAngle += Mth.wrapDegrees((targetAngle - windAngle) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * 0.05F;
        strength += (targetStrength - strength) * 0.05F;
    }

    /** Wind as a Minecraft yaw (the way it blows towards), degrees. */
    public static float windYaw() {
        // direction (cos a, sin a) as a yaw: yaw where forward = (-sin yaw, cos yaw)
        return (float) Math.toDegrees(Math.atan2(-Math.cos(windAngle), Math.sin(windAngle)));
    }

    public static float windAngle() {
        return windAngle;
    }

    public static float strength() {
        return strength;
    }

    public static float currentAngle() {
        return currentAngle;
    }
}
