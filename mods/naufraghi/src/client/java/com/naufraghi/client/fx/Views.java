package com.naufraghi.client.fx;

import com.naufraghi.entity.Hammock;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where the eyes are, in first person, when the body is not standing (the camera goes there). */
public final class Views {
    private Views() {
    }

    public static @Nullable Vec3 eyes(Entity entity, float partial) {
        if (entity.getVehicle() instanceof Hammock h) {
            // lying in the hammock: the head towards its right post, swinging with it
            float swing = Mth.lerp(partial, h.swingO, h.swing) * Mth.DEG_TO_RAD;
            double radius = Hammock.PIVOT_Y - 0.82;
            Vec3 base = h.getPosition(partial);
            float yaw = h.getYRot() * Mth.DEG_TO_RAD;
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
            double side = Math.sin(swing) * radius;
            double up = Hammock.PIVOT_Y - Math.cos(swing) * radius;
            return new Vec3(base.x + rx * 0.62 + fx * side, base.y + up, base.z + rz * 0.62 + fz * side);
        }
        Vec3 down = com.naufraghi.client.pose.Poses.eyes(entity, partial);
        return down != null ? down : Intro.eyes(entity, partial);
    }
}
