package com.disabilities.client.compat;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Minecraft Letale on the client (no dependency: everything by name, and nothing happens without it).
 * Its guide takes the top left corner of the screen, so the icons of the conditions go below it; while
 * its cinematics play (somebody died, everybody wakes up) the cards of new conditions wait.
 */
public final class LetaleClient {
    private LetaleClient() {
    }

    public static final boolean LOADED = FabricLoader.getInstance().isModLoaded("letale");
    /** Letale's guide (the path of icons and the big icon) ends at about this height: ours go under it. */
    public static final int GUIDE_BOTTOM = 72;

    private static final MethodHandle WAKE = find("com.letale.client.run.WakeUp");
    private static final MethodHandle DEATH = find("com.letale.client.run.DeathCinematic");

    private static MethodHandle find(String name) {
        if (!LOADED) {
            return null;
        }
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName(name), "playing", MethodType.methodType(boolean.class));
        } catch (Throwable e) {
            return null;
        }
    }

    private static boolean call(MethodHandle handle) {
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    /** True while Letale's death cinematic or waking up is on screen. */
    public static boolean cinematic() {
        return call(WAKE) || call(DEATH);
    }

    /** Where the icons of the conditions start, from the top of the screen. */
    public static int badgesTop() {
        return LOADED ? GUIDE_BOTTOM : 4;
    }
}
