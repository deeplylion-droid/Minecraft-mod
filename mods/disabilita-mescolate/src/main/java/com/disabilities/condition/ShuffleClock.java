package com.disabilities.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Disabilità Mescolate, on the overworld: ticks left to the next shuffle (counted only while
 * everybody has chosen and someone is playing), whether an operator paused it, how many shuffles
 * there have been. Saved, so a restart does not reset the countdown.
 */
public record ShuffleClock(int left, boolean paused, int round) {
    /** A new world: the first shuffle comes a full period after everyone has chosen. */
    public static final ShuffleClock START = new ShuffleClock(0, false, 0);

    public static final Codec<ShuffleClock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("left", 0).forGetter(ShuffleClock::left),
            Codec.BOOL.optionalFieldOf("paused", false).forGetter(ShuffleClock::paused),
            Codec.INT.optionalFieldOf("round", 0).forGetter(ShuffleClock::round)
    ).apply(i, ShuffleClock::new));

    public ShuffleClock withLeft(int left) {
        return new ShuffleClock(left, this.paused, this.round);
    }

    public ShuffleClock withPaused(boolean paused) {
        return new ShuffleClock(this.left, paused, this.round);
    }
}
