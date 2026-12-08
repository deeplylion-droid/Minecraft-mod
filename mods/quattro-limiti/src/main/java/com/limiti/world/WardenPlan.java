package com.limiti.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Where the "Fino al Warden" world put things, saved on the overworld (packed block positions, or the
 * packed chunk of the forced ancient city; {@link #NONE} = nothing).
 *
 * <p>{@code entrance} is where you stand at the top of the stairs, {@code axis} the direction of the
 * descent (0 east, 1 south, 2 west, 3 north), {@code campStart} and {@code breachEnd} distances along
 * it (see {@link Descent}). {@code city} is the middle of the city (the anchor of its centre piece, at
 * the height of its floor); {@code regionMin}/{@code regionMax} the box of deep dark around it.
 * {@code swept} is set once the sculk sensors and shriekers around the camp have been taken away.
 */
public record WardenPlan(boolean ready, long village, long entrance, int axis, int campStart, int breachEnd, long cityChunk, long city,
        long regionMin, long regionMax, boolean swept) {
    public static final long NONE = Long.MIN_VALUE;
    public static final WardenPlan EMPTY = new WardenPlan(false, NONE, NONE, 0, 0, 0, NONE, NONE, NONE, NONE, false);

    public static final Codec<WardenPlan> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("ready", false).forGetter(WardenPlan::ready),
            Codec.LONG.optionalFieldOf("village", NONE).forGetter(WardenPlan::village),
            Codec.LONG.optionalFieldOf("entrance", NONE).forGetter(WardenPlan::entrance),
            Codec.INT.optionalFieldOf("axis", 0).forGetter(WardenPlan::axis),
            Codec.INT.optionalFieldOf("camp_start", 0).forGetter(WardenPlan::campStart),
            Codec.INT.optionalFieldOf("breach_end", 0).forGetter(WardenPlan::breachEnd),
            Codec.LONG.optionalFieldOf("city_chunk", NONE).forGetter(WardenPlan::cityChunk),
            Codec.LONG.optionalFieldOf("city", NONE).forGetter(WardenPlan::city),
            Codec.LONG.optionalFieldOf("region_min", NONE).forGetter(WardenPlan::regionMin),
            Codec.LONG.optionalFieldOf("region_max", NONE).forGetter(WardenPlan::regionMax),
            Codec.BOOL.optionalFieldOf("swept", false).forGetter(WardenPlan::swept)
    ).apply(i, WardenPlan::new));

    public WardenPlan withSwept() {
        return new WardenPlan(this.ready, this.village, this.entrance, this.axis, this.campStart, this.breachEnd, this.cityChunk, this.city,
                this.regionMin, this.regionMax, true);
    }
}
