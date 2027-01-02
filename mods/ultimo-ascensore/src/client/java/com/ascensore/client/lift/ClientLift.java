package com.ascensore.client.lift;

import com.ascensore.client.people.Monster;
import com.ascensore.lift.Layout;
import com.ascensore.lift.Lift;
import com.ascensore.lift.LiftState;
import com.ascensore.lift.Phase;
import com.ascensore.world.Tower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

/** The lift as this client sees it: the last state the server sent, and what follows from it (the number over the doors, the shaft that runs by). */
public final class ClientLift {
    private ClientLift() {
    }

    /** Blocks per tick of the lift at full speed, and ticks to get there and to stop. */
    private static final float SPEED = 0.30F;
    private static final float START = 16.0F;
    private static final float STOP = 26.0F;

    /** The number before this trip, and how far the shaft had gone when it was asked to go on without an end. */
    private static int from = 50;
    private static double ran;
    private static long flickerUntil;

    public static void receive(LiftState s) {
        LiftState old = Lift.client();
        if (s.what() != Phase.OFF && old.what() == Phase.OFF) {
            Monster.warm();
        }
        if (s.what() == Phase.TRAVEL && old.what() != Phase.TRAVEL) {
            from = old.what() == Phase.INTRO || old.what() == Phase.OFF ? s.floor() : old.floor();
            // out of the black, or after a stop between two floors, the wall of the shaft is already there
            ran = old.what() == Phase.INTRO || old.what() == Phase.STUCK ? 1000.0 : 0.0;
        } else if (s.what() == Phase.TRAVEL && old.what() == Phase.TRAVEL && s.since() != old.since()) {
            // the trip goes on (a break is over): keep the wall where it was
            ran += travelled(old, now(), 0.0F);
            if (s.floor() != old.floor()) {
                from = shown();
            }
        }
        Lift.setClient(s);
    }

    public static void reset() {
        Lift.setClient(LiftState.OFF);
        flickerUntil = 0L;
    }

    public static LiftState state() {
        return Lift.client();
    }

    public static Phase phase() {
        return Lift.client().what();
    }

    /** Is this player in the tower? */
    public static boolean here() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && Tower.isHere(level);
    }

    public static long now() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 0L : level.getGameTime();
    }

    public static float partial() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    public static double gap(float partial) {
        return Lift.client().gap(now(), partial);
    }

    public static float age(float partial) {
        return Lift.client().age(now(), partial);
    }

    // ------------------------------------------------------------------ the trip

    public static boolean travelling() {
        return phase() == Phase.TRAVEL;
    }

    /** -1 down, 1 up, 0 still. */
    public static int direction() {
        LiftState s = Lift.client();
        return s.what() != Phase.TRAVEL ? 0 : s.floor() > from ? 1 : -1;
    }

    /** The number over the doors. */
    public static int shown() {
        LiftState s = Lift.client();
        if (s.what() == Phase.TRAVEL) {
            if (s.length() <= 0) {
                return from;
            }
            float k = s.age(now(), 0.0F) / s.length();
            int floors = s.floor() - from;
            if (Math.abs(floors) <= 1) {
                return k > 0.55F ? s.floor() : from;
            }
            return from + Math.round(floors * Mth.clamp((k - 0.2F) / 0.55F, 0.0F, 1.0F));
        }
        return s.floor();
    }

    /** 0..1, how fast it is going. */
    public static float speed(float partial) {
        LiftState s = Lift.client();
        if (s.what() != Phase.TRAVEL) {
            return 0.0F;
        }
        float t = s.age(now(), partial);
        float up = ran > 0.0 ? 1.0F : Mth.clamp(t / START, 0.0F, 1.0F);
        float down = s.length() <= 0 ? 1.0F : Mth.clamp((s.length() - t) / STOP, 0.0F, 1.0F);
        return Math.min(up, down);
    }

    /** Blocks travelled since this trip began. */
    private static double travelled(LiftState s, long now, float partial) {
        float t = Math.max(0.0F, s.age(now, partial));
        double d = ran > 0.0 ? SPEED * t : t < START ? SPEED * t * t / (2.0 * START) : SPEED * (t - START / 2.0);
        if (s.length() > 0) {
            float left = s.length() - t;
            if (left < STOP) {
                float x = Math.max(0.0F, left);
                double whole = ran > 0.0 ? SPEED * (s.length() - STOP) : SPEED * (s.length() - STOP - START / 2.0);
                d = whole + SPEED * (STOP / 2.0 - x * x / (2.0 * STOP));
            }
        }
        return d;
    }

    public static double travelled(float partial) {
        return ran + travelled(Lift.client(), now(), partial);
    }

    /** Blocks still to go (many, if nobody knows when it ends). */
    public static double toGo(float partial) {
        LiftState s = Lift.client();
        if (s.length() <= 0) {
            return 1000.0;
        }
        float left = Math.max(0.0F, s.length() - s.age(now(), partial));
        return left < STOP ? SPEED * left * left / (2.0 * STOP) : 1000.0;
    }

    /** Ticks after a change of the corridor at which everything there is meshed again. */
    private static int again = -1;

    /**
     * The corridor changes completely in half a second, and the game can lose the last of several rebuilds of the same piece of world that end in the same
     * frame (the older picture arrives last and stays): a wall of the floor above is left hanging in the hall. So once the painting is over, and again just
     * before the doors open, every piece is asked for once more.
     */
    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !here()) {
            return;
        }
        LiftState s = state();
        int t = (int) age(0.0F);
        boolean now = s.what() == Phase.TRAVEL && (t == 38 || s.length() > 0 && s.length() - t == 22) || s.what() == Phase.FLOOR && t == 2 || s.what() == Phase.INTRO && t == 50;
        if (again >= 0 && again-- == 0) {
            now = true;
        }
        if (now) {
            for (int x = Layout.FROM.getX() >> 4; x <= Layout.TO.getX() >> 4; x++) {
                for (int z = 0; z <= Layout.TO.getZ() >> 4; z++) {
                    level.setSectionRangeDirty(x, Layout.FLOOR - 2 >> 4, z, x, Layout.FLOOR + 6 >> 4, z);
                }
            }
        }
    }

    /** Some blocks of the corridor are changing (lamps that go off). */
    public static void changed() {
        again = 12;
    }

    // ------------------------------------------------------------------ the lights

    public static void flicker(int ticks) {
        flickerUntil = Math.max(flickerUntil, now() + ticks);
    }

    /** How much light there is in the lift and around it: 1 = all, 0 = none. */
    public static float light(float partial) {
        LiftState s = Lift.client();
        if (s.dark() == LiftState.BLACK) {
            return 0.0F;
        }
        if (s.dark() == LiftState.OUT) {
            return 0.30F;
        }
        long now = now();
        if (now < flickerUntil || s.dark() == LiftState.FLICKER) {
            // a different flicker every tick, the same for everybody
            int h = (int) (now * 7919L % 97L);
            return h % 5 == 0 ? 0.18F : h % 3 == 0 ? 0.55F : 0.92F;
        }
        return 1.0F;
    }
}
