package com.elementi.net;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The kinds of {@link Net.Event} (titles and words on the screen) and of {@link Net.Show} (things in the world). */
public final class Fx {
    private Fx() {
    }

    // ---- events
    /** The match starts. */
    public static final int START = 1;
    /** Closed by command. */
    public static final int STOPPED = 2;
    /** Paused (a = 1) or resumed. */
    public static final int PAUSED = 3;
    /** You cannot: exclusive a is only for who has it (text = who, by name, "" = nobody: b = 1 there is a relic to find). */
    public static final int CANNOT = 4;
    /** Exclusive a was just done, by text (everybody hears it). */
    public static final int DONE = 5;
    /** Your price hurts you (a = element). */
    public static final int PRICE = 6;
    /** Something about a power that did not work: a = the reason. */
    public static final int NO = 7;
    /** Somebody (text) found the relic of element a. */
    public static final int RELIC = 8;
    /** The dragon is dead (a = seconds). */
    public static final int VICTORY = 9;
    /** You arrived late: you watch (a = -1) or you are element a. */
    public static final int LATE = 10;
    /** The dragon smelled it and comes down (text = whose). */
    public static final int DRAGON = 11;
    /** The swap is done. */
    public static final int SWAPPED = 12;
    /** Hit by a friend's element (a = element, text = who): only for a smile. */
    public static final int FRIEND = 13;

    // ---- reasons of NO
    public static final int NOT_COOKABLE = 0;
    public static final int NOWHERE = 1;
    public static final int NO_ROOM = 2;
    public static final int NOTHING_TO_AIM = 3;

    // ---- shows
    /** A lightning between two points. */
    public static final int ARC = 1;
    /** The gust: a whirl from who to the target (or under himself). */
    public static final int GUST = 2;
    /** The ring of air. */
    public static final int RING = 3;
    /** Something cooked in his hand. */
    public static final int COOKED = 4;
    /** The dash of lightning. */
    public static final int DASH = 5;
    /** Water on somebody's head. */
    public static final int SHOWER = 6;
    /** An explosion of gas. */
    public static final int GAS_BOOM = 7;
    /** The fireball bursts. */
    public static final int FIRE_BURST = 8;
    /** One escaped. */
    public static final int FART = 9;
    /** Sparks on somebody. */
    public static final int SHOCK = 10;
    /** The second jump of Air. */
    public static final int AIR_JUMP = 11;
    /** Clods where the earth rises. */
    public static final int EARTH = 12;

    /** How far an effect is seen. */
    private static final double RANGE = 96.0;

    public static void all(MinecraftServer server, int kind, int a, int b, String text) {
        Net.sendAll(server, new Net.Event(kind, a, b, text));
    }

    public static void to(ServerPlayer player, int kind, int a, int b, String text) {
        Net.send(player, new Net.Event(kind, a, b, text));
    }

    public static void show(ServerLevel level, int kind, @Nullable Entity who, Vec3 from, Vec3 to, double size) {
        Net.Show packet = new Net.Show(kind, who == null ? -1 : who.getId(), (float) from.x, (float) from.y, (float) from.z, (float) to.x, (float) to.y,
                (float) to.z, (float) size);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(from) < RANGE * RANGE || p.position().distanceToSqr(to) < RANGE * RANGE) {
                Net.send(p, packet);
            }
        }
    }

    public static void on(ServerLevel level, int kind, Entity who, double size) {
        Vec3 at = who.position();
        show(level, kind, who, at, at, size);
    }
}
