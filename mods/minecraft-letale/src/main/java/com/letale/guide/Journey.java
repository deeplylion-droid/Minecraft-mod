package com.letale.guide;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The team's progress, saved on the overworld. {@code done} has a bit per finished step (the bit is
 * the step's position in the world's {@link Route}); the positions are packed block positions
 * ({@link #NONE} = unknown): portals the team used and the structures found for a normal world (the
 * fast world has its own plan). {@code dragonDown} is set when the dragon dies in this attempt.
 * It is emptied every time everybody starts again.
 */
public record Journey(int done, long overPortal, long netherPortal, long fortress, long stronghold, boolean dragonDown) {
    public static final long NONE = Long.MIN_VALUE;
    public static final Journey EMPTY = new Journey(0, NONE, NONE, NONE, NONE, false);

    public static final Codec<Journey> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("done", 0).forGetter(Journey::done),
            Codec.LONG.optionalFieldOf("over_portal", NONE).forGetter(Journey::overPortal),
            Codec.LONG.optionalFieldOf("nether_portal", NONE).forGetter(Journey::netherPortal),
            Codec.LONG.optionalFieldOf("fortress", NONE).forGetter(Journey::fortress),
            Codec.LONG.optionalFieldOf("stronghold", NONE).forGetter(Journey::stronghold),
            Codec.BOOL.optionalFieldOf("dragon_down", false).forGetter(Journey::dragonDown)
    ).apply(i, Journey::new));

    public boolean isDone(int position) {
        return (this.done & (1 << position)) != 0;
    }

    /** The first step of the route not done yet ({@link Route#victory()} when they are all done). */
    public int current(Route route) {
        for (int i = 0; i < route.size(); i++) {
            if (!isDone(i)) {
                return i;
            }
        }
        return route.victory();
    }

    public Journey withDone(int done) {
        return new Journey(done, this.overPortal, this.netherPortal, this.fortress, this.stronghold, this.dragonDown);
    }

    public Journey withOverPortal(long pos) {
        return new Journey(this.done, pos, this.netherPortal, this.fortress, this.stronghold, this.dragonDown);
    }

    public Journey withNetherPortal(long pos) {
        return new Journey(this.done, this.overPortal, pos, this.fortress, this.stronghold, this.dragonDown);
    }

    public Journey withFortress(long pos) {
        return new Journey(this.done, this.overPortal, this.netherPortal, pos, this.stronghold, this.dragonDown);
    }

    public Journey withStronghold(long pos) {
        return new Journey(this.done, this.overPortal, this.netherPortal, this.fortress, pos, this.dragonDown);
    }

    public Journey withDragonDown(boolean down) {
        return new Journey(this.done, this.overPortal, this.netherPortal, this.fortress, this.stronghold, down);
    }
}
