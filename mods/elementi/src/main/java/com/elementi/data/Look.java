package com.elementi.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What everybody sees on a player.
 *
 * @param pain    his price is hurting him now (steam on fire, dry water, sparks on thunder)
 * @param peg     the clothes peg on the nose: he is too close to somebody made of gas
 * @param charged thunder: whoever touches him now gets the shock
 */
public record Look(boolean pain, boolean peg, boolean charged) {
    public static final Look NONE = new Look(false, false, false);

    public static final StreamCodec<ByteBuf, Look> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, Look::pain,
            ByteBufCodecs.BOOL, Look::peg,
            ByteBufCodecs.BOOL, Look::charged,
            Look::new);

    public Look pain(boolean v) {
        return new Look(v, this.peg, this.charged);
    }

    public Look peg(boolean v) {
        return new Look(this.pain, v, this.charged);
    }

    public Look charged(boolean v) {
        return new Look(this.pain, this.peg, v);
    }
}
