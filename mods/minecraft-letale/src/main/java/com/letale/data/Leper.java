package com.letale.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player with leprosy (given on purpose, with the bell or the command): which pieces have fallen off
 * ({@code lost}, one bit per {@link com.letale.leprosy.LeperPart}), the game time the next one falls,
 * and since when. Saved and kept at death; every client draws the pieces still on and the holes.
 */
public record Leper(int lost, long next, long since) {
    public static final Codec<Leper> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("lost", 0).forGetter(Leper::lost),
            Codec.LONG.optionalFieldOf("next", 0L).forGetter(Leper::next),
            Codec.LONG.optionalFieldOf("since", 0L).forGetter(Leper::since)
    ).apply(i, Leper::new));

    public static final StreamCodec<ByteBuf, Leper> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Leper::lost,
            ByteBufCodecs.VAR_LONG, Leper::next,
            ByteBufCodecs.VAR_LONG, Leper::since,
            Leper::new);

    public boolean lost(int bit) {
        return (this.lost & bit) != 0;
    }

    public Leper withLost(int lost, long next) {
        return new Leper(lost, next, this.since);
    }
}
