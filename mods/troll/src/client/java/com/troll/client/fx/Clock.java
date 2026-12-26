package com.troll.client.fx;

/** Client ticks since the start: a clock that does not stop when the world's one does. */
public final class Clock {
    private Clock() {
    }

    private static int ticks;

    public static void tick() {
        ticks++;
    }

    public static int ticks() {
        return ticks;
    }

    public static float now(float partial) {
        return ticks + partial;
    }
}
