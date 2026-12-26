package com.troll.creature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a creature player is: his stage (0 = the smallest) and the food eaten towards the next one. Saved, kept on death, known by everybody. */
public record Creature(int stage, float growth) {
    public static final Codec<Creature> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("stage", 0).forGetter(Creature::stage),
            Codec.FLOAT.optionalFieldOf("growth", 0.0F).forGetter(Creature::growth)
    ).apply(i, Creature::new));

    public static final StreamCodec<ByteBuf, Creature> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Creature::stage, ByteBufCodecs.FLOAT, Creature::growth, Creature::new);
}
