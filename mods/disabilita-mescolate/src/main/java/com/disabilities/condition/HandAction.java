package com.disabilities.condition;

/**
 * What the alien hand does on its own. Shared by the server (it decides and applies the effect at
 * {@link #impact}) and the clients (they animate the arm for {@link #duration} ticks).
 */
public enum HandAction {
    /** Slaps its owner in the face. */
    SLAP(22, 7),
    /** Grabs the item in the other hand and throws it away. */
    THROW(24, 9),
    /** Punches whoever is closest. */
    PUNCH(22, 6),
    /** Snatches the item a nearby player is holding. */
    STEAL(26, 8),
    /** Waves at nobody. */
    WAVE(44, 0),
    /** Grabs something and drags its owner along. */
    PULL(24, 5),
    /** Covers its owner's eyes. */
    COVER(70, 6);

    /** How long the arm is busy. */
    public final int duration;
    /** Tick of the animation when the effect happens. */
    public final int impact;

    HandAction(int duration, int impact) {
        this.duration = duration;
        this.impact = impact;
    }

    public static HandAction byOrdinal(int ordinal) {
        HandAction[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }
}
