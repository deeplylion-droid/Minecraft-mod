package com.letale.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What the others see of a player's wounds and illnesses (the effects themselves are known only to
 * the player): the server refreshes it every second from the effects, every client draws it (splinters
 * in the hand, leeches on the body, the splint on the leg, the green skin of the infected...).
 */
public record Look(int flags, int splinters, int leeches) {
    public static final int INFECTED = 1;
    public static final int BLEEDING = 1 << 1;
    public static final int SPLINTERS = 1 << 2;
    public static final int LEG = 1 << 3;
    public static final int SPLINT = 1 << 4;
    public static final int RADIATED = 1 << 5;
    public static final int FEVER = 1 << 6;
    public static final int SICK = 1 << 7;
    public static final int ELECTRIFIED = 1 << 8;
    /** The infection is in its last part: the skin is almost a zombie's. */
    public static final int TURNING = 1 << 9;

    public static final Look NONE = new Look(0, 0, 0);

    public static final StreamCodec<ByteBuf, Look> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Look::flags,
            ByteBufCodecs.VAR_INT, Look::splinters,
            ByteBufCodecs.VAR_INT, Look::leeches,
            Look::new);

    public boolean has(int flag) {
        return (this.flags & flag) != 0;
    }
}
