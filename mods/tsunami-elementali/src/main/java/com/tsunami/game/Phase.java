package com.tsunami.game;

/** Where the game is. One element after the other goes through CALM, TITAN, WAVE, FLOOD, RECEDE, SIEGE, BOSS. */
public enum Phase {
    /** Nothing happens yet: the bunker console (or /tsunami inizia) starts it. */
    IDLE,
    /** Time to prepare: the next titan comes when the countdown ends. */
    CALM,
    /** The titan rises on the horizon and summons its tsunami. */
    TITAN,
    /** The wave runs over the village towards the bunker. */
    WAVE,
    /** Everything under the element: the dome cracks. */
    FLOOD,
    /** The flood goes away and leaves its marks on the village. */
    RECEDE,
    /** The element's creatures come out. */
    SIEGE,
    /** Its boss is here. */
    BOSS,
    /** The void god is dead: it is over. */
    VICTORY;

    public static final Phase[] ALL = values();

    public static Phase byId(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : IDLE;
    }

    /** The phases with water (or lava, or...) over the village. */
    public boolean flooded() {
        return this == WAVE || this == FLOOD || this == RECEDE;
    }
}
