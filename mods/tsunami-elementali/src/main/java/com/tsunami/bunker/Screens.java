package com.tsunami.bunker;

/** The bunker's screens (opened by the server with {@link com.tsunami.net.Net.OpenScreen}). */
public final class Screens {
    private Screens() {
    }

    public static final int CONSOLE = 0;
    public static final int FORGE = 1;
    public static final int LAB = 2;
    public static final int WORKSHOP = 3;
    public static final int TERMINAL = 4;
    /** The armoury of floor 4: the weapons of the storm and of the gold. */
    public static final int ARMORY = 5;
}
