package com.vincoli.vincolo;

import org.jspecify.annotations.Nullable;

/** What one does with his hands: every action has its job ({@link Vincolo#ordinal} is the same). */
public enum Action {
    ROMPERE("rompere", true),
    PIAZZARE("piazzare", true),
    COMBATTERE("combattere", true),
    FABBRICARE("fabbricare", true),
    /** The fifth player: buckets, flint and steel, pearls, eyes, shears, rods... Eating belongs to everybody. */
    USARE("usare", false),
    /** The sixth: doors, chests, levers, villagers. Beds belong to everybody. */
    APRIRE("aprire", false);

    public final String id;
    /** One of the four that matter: who has a job cannot do these, even if nobody has theirs. */
    public final boolean core;

    Action(String id, boolean core) {
        this.id = id;
        this.core = core;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public Vincolo job() {
        return Vincolo.values()[this.ordinal()];
    }

    public static @Nullable Action byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
