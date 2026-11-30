package com.naufraghi.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How much water a player has: 0..20 like the food bar (ten droplets), plus the "exhaustion" that
 * piles up until it costs a point.
 */
public record Thirst(int level, float exhaustion) {
    public static final int MAX = 20;
    public static final Thirst FULL = new Thirst(MAX, 0.0F);
    public static final Codec<Thirst> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("level", MAX).forGetter(Thirst::level),
            Codec.FLOAT.optionalFieldOf("exhaustion", 0.0F).forGetter(Thirst::exhaustion)
    ).apply(i, Thirst::new));
    public static final StreamCodec<ByteBuf, Thirst> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Thirst::level, ByteBufCodecs.FLOAT, Thirst::exhaustion, Thirst::new);

    public Thirst withLevel(int l) {
        return new Thirst(Math.max(0, Math.min(MAX, l)), this.exhaustion);
    }
}
