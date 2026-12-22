package com.ondate.game;

/** Where the game is. */
public enum Phase {
    /** No game: the director chooses scenario and minutes. */
    IDLE,
    /** The countdown to build the bunker. */
    PREPARING,
    /** The siren: a wave (or the boss) is coming. */
    ALARM,
    /** The mobs of a wave are coming out. */
    WAVE,
    /** Between two waves: time to repair. */
    PAUSE,
    /** The boss is out. */
    BOSS,
    /** The boss fell with someone still alive: titles and fireworks for a while, then IDLE. */
    VICTORY,
    /** Everybody died: for a while, then IDLE. */
    DEFEAT;

    public static Phase byId(int id) {
        Phase[] all = values();
        return id >= 0 && id < all.length ? all[id] : IDLE;
    }

    /** True while the waves are running (from the first siren to the boss). */
    public boolean fighting() {
        return this == ALARM || this == WAVE || this == PAUSE || this == BOSS;
    }

    /** True from the start of the building countdown until the end titles. */
    public boolean running() {
        return this != IDLE;
    }

    /** The phases that count down. */
    public boolean countdown() {
        return this == PREPARING || this == ALARM || this == PAUSE || this == VICTORY || this == DEFEAT;
    }
}
