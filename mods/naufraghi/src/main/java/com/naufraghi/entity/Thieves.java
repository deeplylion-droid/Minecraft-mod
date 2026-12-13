package com.naufraghi.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The island's animal thieves (the wild monkeys and the gulls) share one rule since 2.1, when the
 * players could not stand them any more: a theft now and then, never two close together anywhere, and
 * a castaway who was robbed is left alone for a long while.
 *
 * <p>The times live in static fields: in single player they outlive the world (the integrated server
 * stays in the same JVM), so a time "in the future" comes from another world and is ignored.
 */
public final class Thieves {
    private Thieves() {
    }

    /** After an animal theft anywhere, no animal steals again for this long (8 minutes). */
    public static final int GAP = 9600;
    /** A robbed castaway is left alone by every animal for this long (20 minutes). */
    public static final int IMMUNITY = 24000;

    private static final Map<UUID, Long> ROBBED = new HashMap<>();
    private static long last = Long.MIN_VALUE / 2;

    /** May an animal steal anything at all now? */
    public static boolean open(ServerLevel level) {
        long now = level.getGameTime();
        if (last > now) {
            last = Long.MIN_VALUE / 2; // another world's
        }
        return now - last >= GAP;
    }

    /** May an animal steal from this player now? */
    public static boolean mayRob(ServerLevel level, Player p) {
        if (!open(level)) {
            return false;
        }
        Long until = ROBBED.get(p.getUUID());
        long now = level.getGameTime();
        return until == null || now >= until || until - now > IMMUNITY;
    }

    /** An animal has just stolen something (from this player, or from the ground). */
    public static void robbed(ServerLevel level, @Nullable Player p) {
        long now = level.getGameTime();
        last = now;
        if (p != null) {
            ROBBED.put(p.getUUID(), now + IMMUNITY);
        }
    }
}
