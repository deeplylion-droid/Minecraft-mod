package com.catena.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What everybody sees on a player because of the mishaps (synced to all, never saved: the server puts it back).
 *
 * @param ball    drags the iron ball
 * @param need    0 = nothing, else 1 + how far he is with it (0-100)
 * @param watched somebody is looking at him while he tries
 * @param stink   did it in his trousers: he stinks
 * @param sack    dragged along the ground on his back, because he does not walk
 */
public record PlayerState(boolean ball, int need, boolean watched, boolean stink, boolean sack) {
    public static final PlayerState NONE = new PlayerState(false, 0, false, false, false);

    public static final StreamCodec<ByteBuf, PlayerState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PlayerState::ball,
            ByteBufCodecs.VAR_INT, PlayerState::need,
            ByteBufCodecs.BOOL, PlayerState::watched,
            ByteBufCodecs.BOOL, PlayerState::stink,
            ByteBufCodecs.BOOL, PlayerState::sack,
            PlayerState::new);

    public PlayerState sack(boolean sack) {
        return new PlayerState(this.ball, this.need, this.watched, this.stink, sack);
    }

    public boolean needs() {
        return this.need > 0;
    }

    public int done() {
        return Math.max(0, this.need - 1);
    }
}
