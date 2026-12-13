package com.letale.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Where the fast world put things for the zone of the attempt in course, saved on the overworld (packed
 * block positions, or packed chunk positions for the chunks where a structure was forced; {@link #NONE}
 * = nothing).
 */
public record Plan(boolean ready, int zone, long village, long portal, long fortressChunk, long throne, long strongholdChunk, long portalRoom) {
    public static final long NONE = Long.MIN_VALUE;
    public static final Plan EMPTY = new Plan(false, 0, NONE, NONE, NONE, NONE, NONE, NONE);

    public static final Codec<Plan> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("ready", false).forGetter(Plan::ready),
            Codec.INT.optionalFieldOf("zone", 0).forGetter(Plan::zone),
            Codec.LONG.optionalFieldOf("village", NONE).forGetter(Plan::village),
            Codec.LONG.optionalFieldOf("portal", NONE).forGetter(Plan::portal),
            Codec.LONG.optionalFieldOf("fortress_chunk", NONE).forGetter(Plan::fortressChunk),
            Codec.LONG.optionalFieldOf("throne", NONE).forGetter(Plan::throne),
            Codec.LONG.optionalFieldOf("stronghold_chunk", NONE).forGetter(Plan::strongholdChunk),
            Codec.LONG.optionalFieldOf("portal_room", NONE).forGetter(Plan::portalRoom)
    ).apply(i, Plan::new));
}
