package com.naufraghi.raft;

import com.naufraghi.entity.Raft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Which raft tile a player is looking at (to add one next to it, cover it with planks, repair it). */
public final class RaftAim {
    private RaftAim() {
    }

    public record Aim(Raft raft, int x, int z) {
        public Vec3 centre() {
            return new Vec3(this.raft.getX() + this.x, this.raft.deckY(), this.raft.getZ() + this.z);
        }
    }

    /**
     * The tile cell where the player's look meets the deck plane of a raft within reach. {@code existing}:
     * a tile that is there; otherwise a free cell next to the raft where a new tile can go.
     */
    public static @Nullable Aim aim(Player p, double reach, boolean existing) {
        Vec3 eye = p.getEyePosition();
        Vec3 dir = p.getViewVector(1.0F);
        Aim best = null;
        double bestT = Double.MAX_VALUE;
        for (Raft r : Rafts.near(p.level(), new AABB(eye, eye).inflate(reach + 1.0))) {
            double y = r.deckY();
            if (Math.abs(dir.y) < 1.0E-4) {
                continue;
            }
            double t = (y - eye.y) / dir.y;
            if (t < 0 || t > reach + 1.5) {
                continue;
            }
            Vec3 hit = eye.add(dir.scale(t));
            int[] g = r.gridAt(hit.x, hit.z);
            int x = g[0];
            int z = g[1];
            boolean ok = existing ? r.hasTile(x, z) : r.canAdd(x, z);
            if (!ok && !existing) {
                // looking at the raft itself: the free cell right beyond the tile, the way the player looks
                if (r.hasTile(x, z)) {
                    int sx = Math.abs(dir.x) > Math.abs(dir.z) ? (int) Math.signum(dir.x) : 0;
                    int sz = sx == 0 ? (int) Math.signum(dir.z) : 0;
                    for (int i = 1; i <= Raft.MAX * 2 && r.hasTile(x, z); i++) {
                        x += sx;
                        z += sz;
                    }
                    ok = r.canAdd(x, z) && eye.distanceTo(new Vec3(r.getX() + x, y, r.getZ() + z)) <= reach + 1.5;
                }
            }
            if (ok && t < bestT) {
                bestT = t;
                best = new Aim(r, x, z);
            }
        }
        return best;
    }

    /** The raft the player stands on (server or client copy), or null. */
    public static @Nullable Raft standingOn(Player p) {
        for (Raft r : Rafts.near(p.level(), p.getBoundingBox().inflate(0.5, 1.0, 0.5))) {
            if (Math.abs(p.getY() - r.deckY()) < 0.6 && r.tileAt(p.getX(), p.getZ()) != null) {
                return r;
            }
        }
        return null;
    }
}
