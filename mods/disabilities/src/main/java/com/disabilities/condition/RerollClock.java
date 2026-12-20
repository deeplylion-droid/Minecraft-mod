package com.disabilities.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * On the overworld: ticks left to the next random conditions for everybody (counted only while
 * somebody is playing and nobody is still choosing), whether an operator paused it, how many changes
 * there have been. Saved, so a restart does not reset the countdown.
 */
public record RerollClock(int left, boolean paused, int round) {
    /** A new world: the first change comes a full period after the start. */
    public static final RerollClock START = new RerollClock(0, false, 0);

    public static final Codec<RerollClock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("left", 0).forGetter(RerollClock::left),
            Codec.BOOL.optionalFieldOf("paused", false).forGetter(RerollClock::paused),
            Codec.INT.optionalFieldOf("round", 0).forGetter(RerollClock::round)
    ).apply(i, RerollClock::new));

    public RerollClock withLeft(int left) {
        return new RerollClock(left, this.paused, this.round);
    }

    public RerollClock withPaused(boolean paused) {
        return new RerollClock(this.left, paused, this.round);
    }
}
