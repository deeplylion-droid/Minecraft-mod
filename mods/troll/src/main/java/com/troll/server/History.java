package com.troll.server;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Where every player was in the last 16 seconds, one point per tick: the lag sends them back there. */
public final class History {
    private History() {
    }

    public record Point(ResourceKey<Level> level, double x, double y, double z, float yaw, float pitch) {
    }

    private static final int KEEP = 20 * 16;
    private static final Map<UUID, ArrayDeque<Point>> MAP = new HashMap<>();

    public static void record(ServerPlayer p) {
        ArrayDeque<Point> q = MAP.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        q.addLast(new Point(p.level().dimension(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        while (q.size() > KEEP) {
            q.removeFirst();
        }
    }

    /** Where the player was {@code ticks} ago (in the same world); the oldest point if the history is shorter. */
    public static Point back(ServerPlayer p, int ticks) {
        ArrayDeque<Point> q = MAP.get(p.getUUID());
        if (q == null || q.isEmpty()) {
            return null;
        }
        ResourceKey<Level> here = p.level().dimension();
        Point found = null;
        int i = 0;
        Iterator<Point> it = q.descendingIterator();
        while (it.hasNext()) {
            Point pt = it.next();
            if (!pt.level().equals(here)) {
                break;
            }
            found = pt;
            if (i++ >= ticks) {
                break;
            }
        }
        return found;
    }

    static void reset() {
        MAP.clear();
    }

    public static void forget(UUID id) {
        MAP.remove(id);
    }
}
