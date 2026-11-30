package com.naufraghi.pile;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Piles of items lying close together, the same way on the server (to build) and on the client (to
 * show what the pile is becoming).
 */
public final class Piles {
    private Piles() {
    }

    /** Items closer than this belong to the same pile. */
    public static final double LINK = 1.3;
    /** A finished pile waits this long without changes before it builds itself. */
    public static final int SETTLE_TICKS = 40;

    public record Pile(List<ItemEntity> items, Map<Item, Integer> counts, Vec3 centre, boolean water, int youngest) {
        public int size() {
            int n = 0;
            for (int c : this.counts.values()) {
                n += c;
            }
            return n;
        }
    }

    /** Is this item lying still (on the ground, or floating on calm water)? */
    public static boolean resting(ItemEntity e) {
        if (!e.isAlive() || e.getItem().isEmpty() || e.getAge() < 8) {
            return false;
        }
        Vec3 v = e.getDeltaMovement();
        double h = v.x * v.x + v.z * v.z;
        if (e.isInWater()) {
            // things thrown in the sea sink a little and come back up: only the drift counts
            return h < 0.004 || e.getAge() > 60 && h < 0.02;
        }
        return e.onGround() && h < 0.002;
    }

    /** The piles in an area (items that touch each other, chained). */
    public static List<Pile> find(Level level, AABB area) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, area, Piles::resting);
        int n = items.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) {
            parent[i] = i;
        }
        double link2 = LINK * LINK;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                ItemEntity ea = items.get(i);
                ItemEntity eb = items.get(j);
                boolean linked;
                if (ea.isInWater() && eb.isInWater()) {
                    // in the water: close on the surface, at any depth (they bob up and down)
                    double dx = ea.getX() - eb.getX();
                    double dz = ea.getZ() - eb.getZ();
                    linked = dx * dx + dz * dz <= link2 * 1.5 && Math.abs(ea.getY() - eb.getY()) < 12.0;
                } else {
                    linked = ea.distanceToSqr(eb) <= link2;
                }
                if (linked) {
                    int a = root(parent, i);
                    int b = root(parent, j);
                    if (a != b) {
                        parent[a] = b;
                    }
                }
            }
        }
        Map<Integer, List<ItemEntity>> groups = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            groups.computeIfAbsent(root(parent, i), k -> new ArrayList<>()).add(items.get(i));
        }
        List<Pile> piles = new ArrayList<>();
        for (List<ItemEntity> g : groups.values()) {
            Map<Item, Integer> counts = new HashMap<>();
            double x = 0;
            double y = 0;
            double z = 0;
            int wet = 0;
            int youngest = Integer.MAX_VALUE;
            for (ItemEntity e : g) {
                counts.merge(e.getItem().getItem(), e.getItem().getCount(), Integer::sum);
                x += e.getX();
                y += e.getY();
                z += e.getZ();
                if (e.isInWater()) {
                    wet++;
                }
                youngest = Math.min(youngest, e.getAge());
            }
            int k = g.size();
            piles.add(new Pile(g, counts, new Vec3(x / k, y / k, z / k), wet * 2 > k, youngest));
        }
        return piles;
    }

    private static int root(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    /** The recipe this pile is exactly (and where it may be built), or null. */
    public static PileRecipe match(Pile pile) {
        for (PileRecipe r : PileRecipes.ALL) {
            if (r.compare(pile.counts()).matches() && placeOk(r, pile)) {
                return r;
            }
        }
        return null;
    }

    public static boolean placeOk(PileRecipe r, Pile pile) {
        return switch (r.where()) {
            case ANY -> true;
            case LAND -> !pile.water();
            case WATER -> pile.water();
        };
    }

    /**
     * What the pile is on its way to becoming: the recipe that uses everything in it and misses the
     * fewest pieces; if every recipe has something too much, the closest one (to say what to take away).
     */
    public static PileRecipe.Compare hint(Pile pile) {
        PileRecipe.Compare best = null;
        int bestScore = Integer.MAX_VALUE;
        for (PileRecipe r : PileRecipes.ALL) {
            PileRecipe.Compare c = r.compare(pile.counts());
            // how many kinds of the pile this recipe uses at all
            int used = 0;
            for (int h : c.have()) {
                if (h > 0) {
                    used++;
                }
            }
            if (used == 0) {
                continue;
            }
            int score = c.missing() + c.extra() * 10 + (placeOk(r, pile) ? 0 : 50);
            if (score < bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }
}
