package com.natale.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Where the fast Christmas world put things, saved on the overworld (packed block positions, or packed
 * chunk positions for the chunks where a structure was forced; {@link #NONE} = nothing).
 */
public record Plan(boolean ready, long village, long portal, long fortressChunk, long throne, long strongholdChunk, long portalRoom, long tree) {
    public static final long NONE = Long.MIN_VALUE;
    public static final Plan EMPTY = new Plan(false, NONE, NONE, NONE, NONE, NONE, NONE, NONE);

    public static final Codec<Plan> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("ready", false).forGetter(Plan::ready),
            Codec.LONG.optionalFieldOf("village", NONE).forGetter(Plan::village),
            Codec.LONG.optionalFieldOf("portal", NONE).forGetter(Plan::portal),
            Codec.LONG.optionalFieldOf("fortress_chunk", NONE).forGetter(Plan::fortressChunk),
            Codec.LONG.optionalFieldOf("throne", NONE).forGetter(Plan::throne),
            Codec.LONG.optionalFieldOf("stronghold_chunk", NONE).forGetter(Plan::strongholdChunk),
            Codec.LONG.optionalFieldOf("portal_room", NONE).forGetter(Plan::portalRoom),
            Codec.LONG.optionalFieldOf("tree", NONE).forGetter(Plan::tree)
    ).apply(i, Plan::new));
}
