package com.naufraghi.client.clam;

import com.naufraghi.entity.GiantClam;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Held by a giant clam: the diver whose hand it has cannot swim away (their own client pulls them
 * back to the shell, so nothing jerks), only turn round it and beat on it.
 */
public final class ClamHold {
    private ClamHold() {
    }

    private static int holder = -1;

    /** The clam that has this player's hand, if any. */
    public static @Nullable GiantClam holding(LocalPlayer player) {
        Entity e = holder >= 0 ? player.level().getEntity(holder) : null;
        if (e instanceof GiantClam c && c.isAlive() && c.trappedId() == player.getId()) {
            return c;
        }
        holder = -1;
        if (player.tickCount % 5 == 0) {
            for (GiantClam c : player.level().getEntitiesOfClass(GiantClam.class, new AABB(player.blockPosition()).inflate(6.0))) {
                if (c.trappedId() == player.getId()) {
                    holder = c.getId();
                    return c;
                }
            }
        }
        return null;
    }

    public static boolean held() {
        return holder >= 0;
    }

    public static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            holder = -1;
            return;
        }
        GiantClam clam = holding(player);
        if (clam == null) {
            return;
        }
        Vec3 spot = clam.holdSpot(player.position());
        Vec3 pull = spot.subtract(player.position());
        double d = pull.length();
        if (d > 0.08) {
            // back to the shell: the further, the harder
            Vec3 v = pull.scale(Math.min(0.45, 0.25 + d * 0.2) / Math.max(d, 0.35));
            player.setDeltaMovement(v.x, v.y, v.z);
        } else {
            player.setDeltaMovement(Vec3.ZERO);
        }
    }
}
