package com.canta.net;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;

/** The kinds of {@link Net.Event}: titles, words and sounds on the screen. */
public final class Fx {
    private Fx() {
    }

    /** The show opens: drum roll, and the curtain goes up after {@link com.canta.game.Show#CURTAIN} ticks. */
    public static final int OPENING = 1;
    /** Closed by command (a = 1: with the final panel). */
    public static final int STOPPED = 2;
    /** Paused (a = 1) or resumed. */
    public static final int PAUSED = 3;
    /** Somebody (who, text = his name) moved in the red: a = half hearts lost now, b = which joke. */
    public static final int FINE = 4;
    /** She sang for a long time without stopping (a = seconds). */
    public static final int CLAP = 5;
    /** She has been silent too long (a = seconds). */
    public static final int BOO = 6;
    /** The dragon is dead (a = seconds of the match). */
    public static final int VICTORY = 7;
    /** There is another singer (who, text = her name). */
    public static final int SINGER = 8;
    /** Finding the level: a = 1 be quiet, 2 sing, 3 done (b = the level found), 4 nothing was heard. */
    public static final int LEVEL = 9;
    /** Nothing comes from her microphone. */
    public static final int NOTHING = 10;

    public static final UUID NOBODY = Util.NIL_UUID;

    public static void all(MinecraftServer server, int kind, UUID who, int a, int b, String text) {
        Net.sendAll(server, new Net.Event(kind, who, a, b, text));
    }

    public static void to(ServerPlayer player, int kind, UUID who, int a, int b, String text) {
        Net.send(player, new Net.Event(kind, who, a, b, text));
    }
}
