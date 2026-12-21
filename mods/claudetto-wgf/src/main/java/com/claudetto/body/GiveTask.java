package com.claudetto.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;

/** Walks to a player and throws him some items. */
public final class GiveTask implements Task {
    /** From this close he throws even if he cannot walk nearer (items thrown from the hand fly about 3 blocks). */
    private static final double THROW_RANGE = 4.5;
    private final UUID target;
    private final String name;
    private final Predicate<ItemStack> what;
    private final String whatName;
    private int left;
    private int given;
    private @Nullable String outcome;
    private int ticks;

    public GiveTask(UUID target, String name, Predicate<ItemStack> what, String whatName, int count) {
        this.target = target;
        this.name = name;
        this.what = what;
        this.whatName = whatName;
        this.left = Math.max(1, count);
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerPlayer t = p.level().getServer().getPlayerList().getPlayer(target);
        if (t == null || t.level() != p.level()) {
            outcome = name + " non è qui: non posso dargli niente.";
            return Status.FAILED;
        }
        if (Body.count(p, what) == 0) {
            outcome = given > 0 ? "Ho dato " + given + " " + whatName + " a " + name + " (non ne avevo altri)." : "Non ho " + whatName + " da dare.";
            return given > 0 ? Status.DONE : Status.FAILED;
        }
        if (++ticks > 20 * 60) {
            outcome = "Non riesco ad arrivare da " + name + ".";
            return Status.FAILED;
        }
        double distance = p.distanceTo(t);
        if (distance > 2.8) {
            Status s = b.walker.walk(b, p, t.blockPosition(), 1);
            if (s == Status.RUNNING) return Status.RUNNING;
            // The walker is as close as it gets (the player stands on something, or a block corner is in the way):
            // from a few blocks away a throw still gets there
            if (distance > THROW_RANGE) {
                if (s == Status.FAILED) {
                    outcome = "Non riesco ad arrivare da " + name + ".";
                    return Status.FAILED;
                }
                return Status.RUNNING;
            }
        }
        b.lookAt(p, t, 30f);
        if (Body.angleTo(p, t.getEyePosition()) > 15 || ticks % 4 != 0) return Status.RUNNING;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !what.test(s)) continue;
            int n = Math.min(left, s.getCount());
            ItemStack thrown = s.split(n);
            p.drop(thrown, true, Prediction.SERVER_ONLY);
            left -= n;
            given += n;
            break;
        }
        if (left <= 0) {
            outcome = "Ho dato " + given + " " + whatName + " a " + name + ".";
            return Status.DONE;
        }
        return Status.RUNNING;
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto dando " + whatName + " a " + name;
    }
}
