package com.letale;

/** Values the client fills in from the server's packets, so common code (items) can read them on both sides. */
public final class Sided {
    private Sided() {
    }

    /** The most crafted hearts per attempt (the client's copy of the rule). */
    public static volatile int clientCraftedMax = 4;
}
