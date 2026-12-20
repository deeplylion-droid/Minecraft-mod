package com.letale.illness;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;

/**
 * What the illnesses remember about each player between ticks, on the server. Not saved: a new attempt,
 * a disconnection or a restart forgets it (the illnesses themselves are effects, saved by vanilla).
 */
public final class Sick {
    private Sick() {
    }

    public static final class State {
        /** No new cold before this game time (the same cold does not come back at once). */
        public long coldImmuneUntil;
        /** Had a cold the last second (to know when it ends). */
        public boolean hadCold;
        /** The sneeze on its way ("ah... ah..."): at this game time; 0 = none. */
        public long sneezeAt;
        /** Bare-hand work, for the calluses (it goes down by itself). */
        public int handWork;
        /** Ticks sitting in a vehicle in this attempt (hemorrhoids). */
        public int rideTicks;
        /** The last three bites (game times), for the hiccups; the last thing eaten (cramps). */
        public final long[] bites = {-100000L, -100000L, -100000L};
        public int bite;
        public long lastEat = -100000L;
        /** Diarrhea: you have to go until this game time (0 = no urge); the next urge comes at {@code nextUrge}. */
        public long urgeUntil;
        public long nextUrge;
        /** Ticks crouched during the urge. */
        public int squat;
        /** The last game time in the water or in the rain: clean hands for a while. */
        public long lastWet = -100000L;
        /** Ticks of washing (the stink), of sitz bath (hemorrhoids), of holding the breath (hiccups). */
        public int wash;
        public int bath;
        public int breath;
        /** The last landing that hurt (hemorrhoids). */
        public long landPainAt = -100000L;
        public boolean wasCrouching;
        public long crouchPainAt;
        /** Scratching until this game time (the hands are busy). */
        public long scratchUntil;
        /** The next hiccup. */
        public long nextHic;
        /** Leprosy: the way walked since the bell last rang, and the next time the fingers let go. */
        public double walked;
        public long nextSlip;
        /** Where he was at the end of the last tick (the server's xo/zo are already the new position there). */
        public double lastX = Double.NaN;
        public double lastZ = Double.NaN;
        /** Lice: seconds with the head against another player's (by their UUID). */
        public final Map<UUID, Integer> heads = new HashMap<>();
        /** The last "what a stink!" said to this player, the last "ouch". */
        public long smeltAt;
        public long ouchAt;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static State of(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    public static void reset(Player p) {
        STATES.put(p.getUUID(), new State());
    }

    public static void forget(UUID id) {
        STATES.remove(id);
    }

    public static void clear() {
        STATES.clear();
    }
}
