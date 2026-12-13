package com.letale.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A sniper skeleton is aiming at entity {@code target} since game time {@code since} (the red laser). */
public record Aim(int target, long since) {
    public static final StreamCodec<ByteBuf, Aim> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Aim::target,
            ByteBufCodecs.VAR_LONG, Aim::since,
            Aim::new);
}
