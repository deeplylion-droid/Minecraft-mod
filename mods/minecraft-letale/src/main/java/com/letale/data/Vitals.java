package com.letale.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's hearts in this attempt: how many crafted hearts they ate, the highest level they reached
 * (the hearts won with the levels stay even if the levels are spent), and the attempt these belong to.
 */
public record Vitals(int crafted, int bestLevel, int attempt) {
    public static final Vitals NONE = new Vitals(0, 0, 0);

    public static final Codec<Vitals> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("crafted", 0).forGetter(Vitals::crafted),
            Codec.INT.optionalFieldOf("best_level", 0).forGetter(Vitals::bestLevel),
            Codec.INT.optionalFieldOf("attempt", 0).forGetter(Vitals::attempt)
    ).apply(i, Vitals::new));

    public static final StreamCodec<ByteBuf, Vitals> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Vitals::crafted,
            ByteBufCodecs.VAR_INT, Vitals::bestLevel,
            ByteBufCodecs.VAR_INT, Vitals::attempt,
            Vitals::new);
}
