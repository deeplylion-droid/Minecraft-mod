package com.catena.net;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The kinds of {@link Net.Event}: titles, sounds, what the chain does. The names in the text are divided by "|". */
public final class Fx {
    private Fx() {
    }

    /** The race starts (the chains close). */
    public static final int START = 1;
    /** Closed by command. */
    public static final int STOPPED = 2;
    /** Paused (a = 1) or resumed. */
    public static final int PAUSED = 3;
    /** Taken to the other (a = 1: to another dimension; text = who). */
    public static final int PULLED = 4;
    /** a yanked b (entities). */
    public static final int YANK = 5;
    /** You were yanked (a = 1: you held on; text = by whom). */
    public static final int YANKED = 6;
    /** Your next yank in a ticks. */
    public static final int YANK_WAIT = 7;
    /** He holds on (text = who). */
    public static final int HOLDS = 8;
    /** You are not chained to anybody. */
    public static final int NOTHING_TO_PULL = 9;
    /** Tripped up by a chain (text = whose). */
    public static final int TRIPPED = 10;
    /** The roulette of the mishaps spins and stops on a (b = ticks). */
    public static final int SPIN = 11;
    /** Mishap a starts, for b ticks (text = what it means for you, if it does: a name). */
    public static final int MISHAP = 12;
    /** Mishap a is over. */
    public static final int MISHAP_OVER = 13;
    /** The electric chain: a zap between a and b (entities). */
    public static final int ZAP = 14;
    /** Player a is done with his need (b = 1: in his trousers). */
    public static final int DONE = 15;
    /** Couple a reached step b of the guide. */
    public static final int RIVALS = 16;
    /** The End portal is open: no more eyes needed (a = couple that opened it). */
    public static final int END_OPEN = 17;
    /** Couple a won. */
    public static final int VICTORY = 18;
    /** You are free (the winners' shackles open) (a = entity). */
    public static final int FREE = 19;
    /** Hit by a poop (text = who threw it). */
    public static final int SPLAT = 20;
    /** You arrived late: you watch (a = 0) or you are chained to couple a - 1. */
    public static final int LATE = 21;

    public static void all(MinecraftServer server, int kind, int a, int b, String text) {
        Net.sendAll(server, new Net.Event(kind, a, b, text));
    }

    public static void to(ServerPlayer player, int kind, int a, int b, String text) {
        Net.send(player, new Net.Event(kind, a, b, text));
    }

    /** Something on a player or on his chain: to him and to everybody who sees him. */
    public static void chain(ServerPlayer player, int kind, int a, int b) {
        Net.Event e = new Net.Event(kind, a, b, "");
        Net.send(player, e);
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player) {
                Net.send(other, e);
            }
        }
    }
}
