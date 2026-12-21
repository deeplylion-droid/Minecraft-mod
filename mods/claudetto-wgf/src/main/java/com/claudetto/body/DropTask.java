package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Throws things from his bag on the ground like a player pressing Q: in front of him, or onto one spot (he goes next
 * to it and tosses them so that they land there: for the crafting by throwing things in a pile of some mods, or to
 * leave something for a friend). The thrower of each item is him, as for a player.
 */
public final class DropTask implements Task {
    private final Predicate<ItemStack> item;
    private final String itemName;
    private final int count;
    private final @Nullable BlockPos at;
    private int ticks, thrown, walkFails, pause;
    private @Nullable String outcome;

    public DropTask(Predicate<ItemStack> item, String itemName, int count, @Nullable BlockPos at) {
        this.item = item;
        this.itemName = itemName;
        this.count = Math.max(1, count);
        this.at = at == null ? null : at.immutable();
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (++ticks > 20 * 60) return fail("Ci sto mettendo troppo: mi fermo.");
        Vec3 spot = at == null ? null : new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        if (spot != null) {
            double dx = spot.x - p.getX(), dz = spot.z - p.getZ();
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (flat > 2.5 || Math.abs(spot.y - p.getY()) > 3) {
                Status s = b.walker.walk(b, p, at, 1);
                if (s == Status.FAILED) {
                    b.walker.clear();
                    if (++walkFails > 3) return fail("Non riesco ad arrivare vicino a " + at.getX() + " " + at.getY() + " " + at.getZ() + ".");
                }
                if (s != Status.DONE) return Status.RUNNING;
            }
            if (flat < 1.8 && thrown == 0) {
                // Too close: he would pick them up again as soon as they can be picked up (like any player)
                Vec3 away = flat < 0.1 ? new Vec3(1, 0, 0) : new Vec3(-dx / flat, 0, -dz / flat);
                BlockPos back = BlockPos.containing(spot.add(away.scale(2.4)));
                if (b.walker.walk(b, p, back, 0) != Status.FAILED && ticks < 20 * 8) return Status.RUNNING;
            }
            b.walker.clear();
            b.look(p, spot, 40f);
            if (Body.angleTo(p, spot) > 30) return Status.RUNNING;
        }
        if (pause > 0) {
            pause--;
            return Status.RUNNING;
        }
        ItemStack stack = find(p);
        if (stack == null) {
            if (thrown > 0) return done(spot);
            return fail("Non ho " + itemName + ".");
        }
        int n = Math.min(count - thrown, stack.getCount());
        ItemStack part = stack.split(n);
        ItemEntity e = new ItemEntity(level, p.getX(), p.getEyeY() - 0.3, p.getZ(), part);
        e.setThrower(p);
        e.setPickUpDelay(40);
        e.setDeltaMovement(spot != null ? toss(e.position(), spot) : p.getLookAngle().scale(0.3).add(0, 0.1, 0));
        level.addFreshEntity(e);
        Body.swing(p);
        thrown += n;
        pause = 8;
        return thrown >= count ? done(spot) : Status.RUNNING;
    }

    /**
     * The velocity that makes a thrown item stop on {@code spot}: the flight of an item (gravity 0.04 a tick, then the
     * move, then air drag 0.98) and the slide on the ground after it lands (drag 0.6 × 0.98 a tick).
     */
    static Vec3 toss(Vec3 from, Vec3 spot) {
        double dy = spot.y - from.y;
        double vy = dy > -0.2 ? Math.sqrt(2 * 0.04 * (dy + 0.6)) + 0.04 : 0.12;
        double y = 0, v = vy, air = 0, f = 1;
        int t = 0;
        while (t < 200) {
            v -= 0.04;
            y += v;
            air += f;
            f *= 0.98;
            v *= 0.98;
            t++;
            if (v < 0 && y <= dy) break;
        }
        double slide = f * (0.588 / (1 - 0.588));
        double k = air + slide;
        return new Vec3((spot.x - from.x) / k, vy, (spot.z - from.z) / k);
    }

    private @Nullable ItemStack find(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && item.test(s)) return s;
        }
        ItemStack off = p.getOffhandItem();
        return !off.isEmpty() && item.test(off) ? off : null;
    }

    private Status done(@Nullable Vec3 spot) {
        outcome = "Ho buttato " + thrown + " " + itemName + (at != null ? " a " + at.getX() + " " + at.getY() + " " + at.getZ() : " davanti a me")
                + (thrown < count ? " (non ne avevo di più)" : "") + ".";
        return Status.DONE;
    }

    private Status fail(String why) {
        outcome = why;
        return Status.FAILED;
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "butto " + count + " " + itemName + (at != null ? " a " + at.getX() + " " + at.getY() + " " + at.getZ() : "");
    }
}
