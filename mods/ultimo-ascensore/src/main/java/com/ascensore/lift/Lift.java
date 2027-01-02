package com.ascensore.lift;

import net.minecraft.world.level.Level;

/** The state of the lift for whoever asks: one for the server, one for the client (in single player both are in the same program). */
public final class Lift {
    private Lift() {
    }

    private static volatile LiftState server = LiftState.OFF;
    private static volatile LiftState client = LiftState.OFF;

    public static LiftState of(Level level) {
        return level.isClientSide() ? client : server;
    }

    public static LiftState server() {
        return server;
    }

    public static LiftState client() {
        return client;
    }

    public static void setServer(LiftState s) {
        server = s;
    }

    public static void setClient(LiftState s) {
        client = s;
    }
}
