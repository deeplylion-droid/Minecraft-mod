package com.naufraghi.raft;

import com.naufraghi.entity.Raft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The rafts alive in each world (client and server keep their own), so that every moving entity can
 * collide with the raft tiles without searching the world for them.
 */
public final class Rafts {
    private Rafts() {
    }

    private static final Map<Level, List<Raft>> BY_LEVEL = Collections.synchronizedMap(new WeakHashMap<>());

    public static void track(Raft r) {
        List<Raft> list = BY_LEVEL.computeIfAbsent(r.level(), l -> new ArrayList<>());
        synchronized (list) {
            if (!list.contains(r)) {
                list.add(r);
            }
        }
    }

    public static List<Raft> near(Level level, AABB area) {
        List<Raft> list = BY_LEVEL.get(level);
        if (list == null) {
            return List.of();
        }
        List<Raft> out = new ArrayList<>(2);
        synchronized (list) {
            list.removeIf(r -> r.isRemoved());
            for (Raft r : list) {
                if (r.worldBounds().intersects(area)) {
                    out.add(r);
                }
            }
        }
        return out;
    }

    /** The tiles of the rafts that touch {@code area}, as collision shapes (added to the entities' collisions). */
    public static List<VoxelShape> shapes(Entity who, AABB area) {
        if (who instanceof Raft) {
            return List.of();
        }
        List<Raft> rafts = near(who.level(), area);
        if (rafts.isEmpty()) {
            return List.of();
        }
        List<VoxelShape> out = new ArrayList<>();
        for (Raft r : rafts) {
            for (int k : r.tiles().keySet()) {
                AABB b = r.tileBox(Raft.kx(k), Raft.kz(k));
                if (b.intersects(area)) {
                    out.add(Shapes.create(b));
                }
            }
        }
        return out;
    }
}
