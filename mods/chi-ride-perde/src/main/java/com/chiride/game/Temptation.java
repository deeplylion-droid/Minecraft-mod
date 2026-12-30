package com.chiride.game;

import org.jspecify.annotations.Nullable;

/** What tries to make them laugh, for some seconds. */
public enum Temptation {
    /** Everybody's voice is high. */
    HELIUM("elio", true),
    /** Everybody's voice is low. */
    OGRE("orco", true),
    /** Whatever somebody says, a parrot says again. */
    PARROT("pappagallo", true),
    /** Enormous heads. */
    HEADS("testoni", false),
    /** Every jump is a fart. */
    FARTS("scoregge", false),
    /** Everybody upside down. */
    UPSIDE_DOWN("capovolti", false),
    /** An audience laughs at everything that is said. */
    LAUGH_TRACK("risate", true),
    /** Who stands still dances (badly). */
    DANCE("ballo", false);

    public final String id;
    /** It needs the voice chat. */
    public final boolean voice;

    Temptation(String id, boolean voice) {
        this.id = id;
        this.voice = voice;
    }

    public static @Nullable Temptation byName(String s) {
        for (Temptation t : values()) {
            if (t.id.equalsIgnoreCase(s)) {
                return t;
            }
        }
        return null;
    }

    public static @Nullable Temptation byId(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
