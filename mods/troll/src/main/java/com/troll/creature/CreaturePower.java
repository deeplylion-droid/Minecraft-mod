package com.troll.creature;

import org.jspecify.annotations.Nullable;

/** What the creature can do besides biting: each stage of the file unlocks one. */
public enum CreaturePower {
    /** A burst forward that hurts whoever it goes through; out of the water, a leap. */
    DASH("scatto"),
    /** Jaws that crush a ball of blocks in front. */
    CRUNCH("morso"),
    /** A ring of water that sweeps players and mobs away. */
    WAVE("onda"),
    /** Other sharks come and fight for the creature. */
    CALL("richiamo");

    public static final CreaturePower[] ALL = values();
    /** Its name in the file. */
    public final String id;

    CreaturePower(String id) {
        this.id = id;
    }

    public static @Nullable CreaturePower byId(String id) {
        for (CreaturePower p : ALL) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    public static @Nullable CreaturePower byIndex(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : null;
    }
}
