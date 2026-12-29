package com.disabilities.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * On the overworld: is the "every disability at once" challenge on (1.3.0), the ticks to the next turn of those that
 * cannot stay together, whether it is paused, how many turns there have been, how long it has been going on, and which
 * challenge it is (who was away when it started, or when the last one ended, must not go on with an old hand).
 */
public record AllClock(boolean on, int left, boolean paused, int turn, long time, int game) {
    public static final AllClock OFF = new AllClock(false, 0, false, 0, 0L, 0);

    public static final Codec<AllClock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("on", false).forGetter(AllClock::on),
            Codec.INT.optionalFieldOf("left", 0).forGetter(AllClock::left),
            Codec.BOOL.optionalFieldOf("paused", false).forGetter(AllClock::paused),
            Codec.INT.optionalFieldOf("turn", 0).forGetter(AllClock::turn),
            Codec.LONG.optionalFieldOf("time", 0L).forGetter(AllClock::time),
            Codec.INT.optionalFieldOf("game", 0).forGetter(AllClock::game)
    ).apply(i, AllClock::new));
}
