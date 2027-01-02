package com.ascensore.lift;

/** What is happening in the lift. */
public enum Phase {
    /** Nobody is playing. */
    OFF,
    /** Black screen, the title, everybody is put in the lift. */
    INTRO,
    /** Between two floors. */
    TRAVEL,
    /** Stopped between two floors, in the dark: something wants to open the doors. */
    STUCK,
    /** At a floor, doors opening, open or closing. */
    FLOOR,
    /** The doors have just shut: what is outside bangs on them. */
    SHUT,
    /** Something got in. */
    LOST,
    /** The ground floor: out! */
    HALL;

    private static final Phase[] ALL = values();

    public static Phase of(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : OFF;
    }
}
