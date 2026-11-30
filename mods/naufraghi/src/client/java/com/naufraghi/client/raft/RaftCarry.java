package com.naufraghi.client.raft;

import com.naufraghi.entity.Raft;
import com.naufraghi.raft.Rafts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;

/**
 * The local player rides the raft they stand on: after every tick they are moved by as much as the
 * raft moved (also for a moment after jumping, so a jump lands on the same spot of the deck). The
 * server does the same for items and mobs; every client carries its own player.
 */
public final class RaftCarry {
    private RaftCarry() {
    }

    private static Raft last;
    private static int air;

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || p.isPassenger() || p.isSpectator() || p.getAbilities().flying) {
            last = null;
            return;
        }
        Raft on = null;
        AABB box = p.getBoundingBox();
        // on the client the raft moves in commonTick (interpolation), before its tick: this tick's step is pos - old pos
        for (Raft r : Rafts.near(mc.level, box.inflate(0.2, 1.0, 0.2))) {
            double feet = p.getY();
            double deckNow = r.getY() + Raft.DECK;
            double deckOld = r.yo + Raft.DECK;
            boolean height = feet > Math.min(deckNow, deckOld) - 0.08 && feet < Math.max(deckNow, deckOld) + 0.12;
            if (height && (r.tileAt(p.getX() + (r.getX() - r.xo), p.getZ() + (r.getZ() - r.zo)) != null || r.tileAt(p.getX(), p.getZ()) != null)) {
                on = r;
                break;
            }
        }
        if (on != null && p.onGround()) {
            last = on;
            air = 0;
        } else if (last != null && !p.onGround() && air < 14 && !last.isRemoved()) {
            air++;
            on = last;
        } else {
            last = null;
            on = null;
        }
        if (on == null) {
            return;
        }
        double dx = on.getX() - on.xo;
        double dy = on.getY() - on.yo;
        double dz = on.getZ() - on.zo;
        if (dx * dx + dy * dy + dz * dz < 1.0E-10) {
            return;
        }
        AABB moved = p.getBoundingBox().move(dx, dy, dz);
        if (mc.level.noBlockCollision(p, moved.deflate(0.01))) {
            p.setPos(p.getX() + dx, p.getY() + dy, p.getZ() + dz);
        }
    }
}
