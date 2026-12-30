package com.chiride.net;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;

/** The kinds of {@link Net.Event}: titles, words and sounds on the screen. */
public final class Fx {
    private Fx() {
    }

    /** Silence in the hall: three knocks (a = hearts of everybody). */
    public static final int OPENING = 1;
    /** Closed by command (a = 1: with the final panel). */
    public static final int STOPPED = 2;
    /** Paused (a = 1) or resumed. */
    public static final int PAUSED = 3;
    /** He laughed (who; a = hearts left, b = which joke; text = his name). */
    public static final int LAUGH = 4;
    /** The VAR has decided (who; a = 1 he did laugh, 0 innocent; b = votes; text = his name). */
    public static final int VERDICT = 5;
    /** The number of votes has changed (a = how many, b = 1 you have voted). */
    public static final int VOTES = 6;
    /** Out: he is a whole clown (who, text = his name, a = how many are left). */
    public static final int OUT = 7;
    /** A temptation begins (a = which, who = the ghost who called it, or nobody; text = his name). */
    public static final int TEMPT = 8;
    /** ... and ends (a = which). */
    public static final int TEMPT_END = 9;
    /** The last serious person (who, text = his name; a = seconds of the match; b = 1 the dragon is dead). */
    public static final int VICTORY = 10;
    /** Accusing is not possible now: a = 1 the VAR is busy, 2 the referee is tired of you (b = seconds). */
    public static final int CANNOT = 11;
    /** A wrong accusation: a = yellow cards, b = 1 it cost a heart; who, text = the accuser. */
    public static final int CARD = 12;
    /** /risate prova: heard (who, text = his name, a = how sure, 0-100). */
    public static final int HEARD = 13;
    /** /risate prova begins (a = seconds) or is over (a = 0). */
    public static final int TRIAL = 14;
    /** A heart given back by command (who, a = hearts left). */
    public static final int HEART = 15;
    /** The best laugh of the match is played again (who, text = his name, a = ticks). */
    public static final int BEST = 16;
    /** An audience laughs (LAUGH_TRACK), or a parrot speaks (PARROT): only for the picture (a = which). */
    public static final int CHORUS = 17;

    public static final UUID NOBODY = Util.NIL_UUID;

    public static void all(MinecraftServer server, int kind, UUID who, int a, int b, String text) {
        Net.sendAll(server, new Net.Event(kind, who, a, b, text));
    }

    public static void to(ServerPlayer player, int kind, UUID who, int a, int b, String text) {
        Net.send(player, new Net.Event(kind, who, a, b, text));
    }
}
