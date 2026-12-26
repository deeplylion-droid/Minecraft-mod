package com.soldi.net;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The kinds of {@link Net.Event}: titles, sounds, money in the air. The names in the text are divided by "|". */
public final class Fx {
    private Fx() {
    }

    /** The match starts (a = your money; 0 = you only watch). */
    public static final int START = 1;
    /** Closed by the director (a = 1 if it was still running). */
    public static final int STOPPED = 2;
    /** Paused (a = 1) or resumed. */
    public static final int PAUSED = 3;
    /** Somebody is out (a = how many are left, b = why or -1, text = id|name). */
    public static final int OUT = 4;
    /** You are out (a = why or -1). */
    public static final int YOU_ARE_OUT = 5;
    /** The body of who goes broke (a = entity). */
    public static final int BROKE_HERE = 6;
    /** Won (a = 1 because the dragon is dead, b = the money, text = who). */
    public static final int VICTORY = 7;
    /** Everybody is out. */
    public static final int NOBODY = 8;
    /** The collector comes in a seconds. */
    public static final int TAX_SOON = 9;
    /** He is here (a = how much). */
    public static final int TAX = 10;
    /** Player a gave the collector b his money. */
    public static final int TAXED = 11;
    /** Player a had nothing for the collector b: the stamp. */
    public static final int STAMPED = 12;
    /** An event of the file starts (a = its kind, text = icon|name). */
    public static final int EVENT = 13;
    /** The prices are back to normal (text = icon|name). */
    public static final int EVENT_OVER = 14;
    /** The lottery stopped (a = the prize, text = id|name). */
    public static final int LOTTERY_WON = 15;
    /** Robin Hood (a = how much, text = from|to). */
    public static final int ROBIN = 16;
    /** A banknote of the rain (text = x|y|z). */
    public static final int RAIN_NOTE = 17;
    /** Player a handed banknotes to player b. */
    public static final int HANDED = 18;
    /** It cannot be done: only the sound. */
    public static final int ERROR = 19;
    /** A button of the remote worked. */
    public static final int CLICK = 20;

    public static void all(MinecraftServer server, int kind, int a, int b, String text) {
        Net.sendAll(server, new Net.Event(kind, a, b, text));
    }

    public static void to(ServerPlayer player, int kind, int a, int b, String text) {
        Net.send(player, new Net.Event(kind, a, b, text));
    }

    /** To a player and to everybody who sees him. */
    public static void near(ServerPlayer player, int kind, int a, int b, String text) {
        Net.Event e = new Net.Event(kind, a, b, text);
        Net.send(player, e);
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player) {
                Net.send(other, e);
            }
        }
    }
}
