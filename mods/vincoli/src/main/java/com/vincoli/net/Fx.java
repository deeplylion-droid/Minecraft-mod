package com.vincoli.net;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The kinds of {@link Net.Event}: titles, words and sounds on the screen. */
public final class Fx {
    private Fx() {
    }

    /** The cards are dealt: from now on it counts. */
    public static final int START = 1;
    /** Closed by command: everybody is free. */
    public static final int STOPPED = 2;
    /** Paused (a = 1) or resumed. */
    public static final int PAUSED = 3;
    /** You cannot: a = what (see {@link Net.Tried}). */
    public static final int CANNOT = 4;
    /** The change is done (a = which one). */
    public static final int CHANGED = 5;
    /** The dragon is dead (a = seconds). */
    public static final int VICTORY = 6;
    /** You arrived late (a = your constraints, -1 = you watch), or you were given or freed of something by hand (b = 1). */
    public static final int YOURS = 7;
    /** Somebody (text = "who|for whom") does the job (a) of who left; b = 1: he came back and does it himself again;
     * b = 2: he has just arrived and takes one of the two jobs of the other. */
    public static final int COVER = 8;
    /** Your armour went into your pockets (b = 0) or you tried to put it on (b = 1). */
    public static final int UNDRESSED = 9;
    /** You are too big for this place: you stay small until there is room. */
    public static final int NO_ROOM = 10;
    /** The damage of a friend (text) hit you too. */
    public static final int SHARED = 11;
    /** A friend (text) fed you (a = 0) or you fed him (a = 1), or he is full (a = 2). */
    public static final int FED = 12;

    public static void all(MinecraftServer server, int kind, int a, int b, String text) {
        Net.sendAll(server, new Net.Event(kind, a, b, text));
    }

    public static void to(ServerPlayer player, int kind, int a, int b, String text) {
        Net.send(player, new Net.Event(kind, a, b, text));
    }
}
