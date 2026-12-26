package com.troll.creature;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What the creature is doing, so every client plays the same animation from the same tick: the last action and
 * its game time, when it last grew and from which stage. Not saved.
 */
public record CreatureAct(int kind, long at, long grownAt, int from) {
    public static final int NONE = 0;
    public static final int BITE = 1;
    public static final int DASH = 2;
    public static final int CRUNCH = 3;
    public static final int WAVE = 4;
    public static final int CALL = 5;
    public static final int EAT = 6;

    /** Ticks each action lasts. */
    public static int length(int kind) {
        return switch (kind) {
            // as long as the giant's animations (the smaller ones stop earlier by themselves)
            case BITE, EAT, CRUNCH -> 14;
            case DASH -> 16;
            case WAVE -> 24;
            case CALL -> 36;
            default -> 0;
        };
    }

    /** Ticks from the start of a bite (or a crunch) to the teeth shutting. */
    public static final int SNAP = 6;

    /** Ticks the body takes to swell to its new size. */
    public static final int GROW = 40;

    public static final CreatureAct IDLE = new CreatureAct(NONE, 0L, -1000L, 0);

    public static final StreamCodec<ByteBuf, CreatureAct> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CreatureAct::kind, ByteBufCodecs.VAR_LONG, CreatureAct::at,
            ByteBufCodecs.VAR_LONG, a -> a.grownAt + 1000L, ByteBufCodecs.VAR_INT, CreatureAct::from,
            (kind, at, grown, from) -> new CreatureAct(kind, at, grown - 1000L, from));

    public CreatureAct with(int kind, long now) {
        return new CreatureAct(kind, now, this.grownAt, this.from);
    }

    public CreatureAct grown(int from, long now) {
        return new CreatureAct(this.kind, this.at, now, from);
    }

    /** The action at {@code now}, NONE when it is over. */
    public int playing(long now) {
        long age = now - this.at;
        return age >= 0 && age < length(this.kind) ? this.kind : NONE;
    }
}
