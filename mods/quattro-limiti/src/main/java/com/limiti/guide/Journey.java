package com.limiti.guide;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The team's progress, saved on the overworld. {@code done} has a bit per finished step; the
 * positions are packed block positions ({@link #NONE} = unknown): portals the team used and the
 * structures found for a normal world (the special world has its own plan).
 */
public record Journey(int done, long overPortal, long netherPortal, long fortress, long stronghold) {
    public static final long NONE = Long.MIN_VALUE;
    public static final Journey EMPTY = new Journey(0, NONE, NONE, NONE, NONE);

    public static final Codec<Journey> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("done", 0).forGetter(Journey::done),
            Codec.LONG.optionalFieldOf("over_portal", NONE).forGetter(Journey::overPortal),
            Codec.LONG.optionalFieldOf("nether_portal", NONE).forGetter(Journey::netherPortal),
            Codec.LONG.optionalFieldOf("fortress", NONE).forGetter(Journey::fortress),
            Codec.LONG.optionalFieldOf("stronghold", NONE).forGetter(Journey::stronghold)
    ).apply(i, Journey::new));

    public boolean isDone(Step step) {
        return (this.done & (1 << step.ordinal())) != 0;
    }

    /** The first step not done yet ({@link Step#VICTORY} when they are all done). */
    public int current() {
        for (Step step : Step.ALL) {
            if (!isDone(step)) {
                return step.ordinal();
            }
        }
        return Step.VICTORY;
    }

    public Journey withDone(int done) {
        return new Journey(done, this.overPortal, this.netherPortal, this.fortress, this.stronghold);
    }

    public Journey withOverPortal(long pos) {
        return new Journey(this.done, pos, this.netherPortal, this.fortress, this.stronghold);
    }

    public Journey withNetherPortal(long pos) {
        return new Journey(this.done, this.overPortal, pos, this.fortress, this.stronghold);
    }

    public Journey withFortress(long pos) {
        return new Journey(this.done, this.overPortal, this.netherPortal, pos, this.stronghold);
    }

    public Journey withStronghold(long pos) {
        return new Journey(this.done, this.overPortal, this.netherPortal, this.fortress, pos);
    }
}
