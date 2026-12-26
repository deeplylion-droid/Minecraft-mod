package com.troll.creature;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How long the creature still lasts out of the water: {@code left} ticks at the game time {@code since}; from then on
 * it goes down (dry) or fills up again (wet). Only the changes travel, each side counts by itself. Not saved.
 */
public record CreatureAir(boolean dry, int left, long since) {
    /** It gets its breath back this many times faster than it loses it. */
    public static final int REFILL = 5;

    public static final StreamCodec<ByteBuf, CreatureAir> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CreatureAir::dry, ByteBufCodecs.VAR_INT, CreatureAir::left, ByteBufCodecs.VAR_LONG, CreatureAir::since, CreatureAir::new);

    public int at(long now, int most) {
        long d = Math.max(0L, now - this.since);
        return (int) Math.max(0L, Math.min(most, this.dry ? this.left - d : this.left + d * REFILL));
    }
}
