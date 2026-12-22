package com.troll.client;

import com.troll.data.Status;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** The tricks that move the local player: each client moves only its own player (the server watches). */
public final class LocalTricks {
    private LocalTricks() {
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        Status s = ClientState.status();
        long now = ClientState.now();
        if (s.ghost(now)) {
            // no block holds him: he sinks slowly, never faster than this and never below the floor of the trick
            double sink = ClientState.config.ghostSink() / 20.0;
            Vec3 v = p.getDeltaMovement();
            double vy = Math.max(-sink, Math.min(v.y, 0.0));
            if (p.getY() <= s.ghostFloor() + 0.001) {
                p.setPos(p.getX(), s.ghostFloor(), p.getZ());
                vy = 0.0;
            }
            p.setDeltaMovement(v.x, vy, v.z);
            p.setOnGround(false);
            p.resetFallDistance();
        }
    }
}
