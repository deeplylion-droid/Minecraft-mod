package com.ondate.net;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The kinds of {@link Net.Event}: big titles, sounds, shakes. */
public final class Fx {
    private Fx() {
    }

    /** The building countdown starts (number = minutes). */
    public static final int PREPARE = 1;
    /** The siren starts: a wave is coming (number = wave, strength = alarm 1/2). */
    public static final int ALARM = 2;
    /** The wave is here (number = wave). */
    public static final int WAVE = 3;
    /** The wave is beaten (number = wave). */
    public static final int CLEARED = 4;
    /** The boss is here (text = its name). */
    public static final int BOSS = 5;
    public static final int VICTORY = 6;
    /** Everybody died (number = the wave reached). */
    public static final int DEFEAT = 7;
    /** A player is out (text = name). */
    public static final int PLAYER_OUT = 8;
    /** The ground shakes (strength 0-1, number = ticks). */
    public static final int SHAKE = 9;
    /** The director paused (number 1) or resumed (0). */
    public static final int PAUSED = 10;
    /** The game was stopped by the director. */
    public static final int STOPPED = 11;
    /** A beep of the remote for the director. */
    public static final int CLICK = 12;
    /** The countdown was changed by the director (number = seconds added, may be negative). */
    public static final int TIME = 13;

    public static void all(MinecraftServer server, int kind, int number, float strength, String text) {
        Net.sendAll(server, new Net.Event(kind, number, strength, text));
    }

    public static void to(ServerPlayer player, int kind, int number, float strength, String text) {
        Net.send(player, new Net.Event(kind, number, strength, text));
    }
}
