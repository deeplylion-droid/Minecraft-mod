package com.ondate.abyss;

/** Where the house is. */
public enum AbyssPhase {
    /** No game. */
    IDLE,
    /** On the surface: the countdown to build. */
    BUILD,
    /** The siren: it is about to go down. */
    SIREN,
    /** Between a stop and the next. */
    DIVE,
    /** Held at a depth: pressure and monsters. */
    STAGE,
    /** Just above the bottom, with the boss around. */
    BOSS,
    /** On the bottom with somebody alive. */
    VICTORY,
    /** Nobody left. */
    DEFEAT;

    public static AbyssPhase byId(int id) {
        AbyssPhase[] all = values();
        return id >= 0 && id < all.length ? all[id] : IDLE;
    }

    /** From the moment the house leaves the surface until the end titles. */
    public boolean under() {
        return this == DIVE || this == STAGE || this == BOSS;
    }

    /** The house (and everybody) is in the deep, end titles included. */
    public boolean deep() {
        return this.under() || this == VICTORY || this == DEFEAT;
    }

    public boolean running() {
        return this != IDLE;
    }
}
