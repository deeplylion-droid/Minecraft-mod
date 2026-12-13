package com.letale.client.run;

import com.letale.net.Net;
import org.jspecify.annotations.Nullable;

/** The client's copy of the attempts' state. */
public final class RunClient {
    private RunClient() {
    }

    private static Net.@Nullable RunState state;

    public static void receive(Net.RunState s) {
        state = s;
        com.letale.Sided.clientCraftedMax = s.craftedMax();
    }

    public static Net.@Nullable RunState state() {
        return state;
    }

    public static void reset() {
        state = null;
    }

    /** The HUD of the mod shows only while playing (not during the cinematic and the wake-up). */
    public static boolean showHud() {
        return !DeathCinematic.playing() && !WakeUp.playing();
    }
}
