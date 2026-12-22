package com.troll.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * What the king's tricks are doing to a player right now (game times, so every side agrees): controls
 * inverted, ghost (no blocks hold him, he sinks down to {@code ghostFloor}), floating, the antivirus,
 * the lag that is pulling him back. Not saved, known by every client (the others see it too).
 */
public record Status(long invertedUntil, long ghostUntil, int ghostFloor, long floatUntil, long immuneUntil, long lagUntil, long installUntil) {
    public static final Status NONE = new Status(0L, 0L, 0, 0L, 0L, 0L, 0L);

    public static final StreamCodec<ByteBuf, Status> STREAM_CODEC = StreamCodec.of((raw, s) -> {
        FriendlyByteBuf b = new FriendlyByteBuf(raw);
        b.writeVarLong(s.invertedUntil);
        b.writeVarLong(s.ghostUntil);
        b.writeVarInt(s.ghostFloor);
        b.writeVarLong(s.floatUntil);
        b.writeVarLong(s.immuneUntil);
        b.writeVarLong(s.lagUntil);
        b.writeVarLong(s.installUntil);
    }, raw -> {
        FriendlyByteBuf b = new FriendlyByteBuf(raw);
        return new Status(b.readVarLong(), b.readVarLong(), b.readVarInt(), b.readVarLong(), b.readVarLong(), b.readVarLong(), b.readVarLong());
    });

    public boolean inverted(long now) {
        return now < this.invertedUntil;
    }

    public boolean ghost(long now) {
        return now < this.ghostUntil;
    }

    public boolean floating(long now) {
        return now < this.floatUntil;
    }

    public boolean immune(long now) {
        return now < this.immuneUntil;
    }

    public boolean lagging(long now) {
        return now < this.lagUntil;
    }

    public Status withInverted(long t) {
        return new Status(t, this.ghostUntil, this.ghostFloor, this.floatUntil, this.immuneUntil, this.lagUntil, this.installUntil);
    }

    public Status withGhost(long t, int floor) {
        return new Status(this.invertedUntil, t, floor, this.floatUntil, this.immuneUntil, this.lagUntil, this.installUntil);
    }

    public Status withFloat(long t) {
        return new Status(this.invertedUntil, this.ghostUntil, this.ghostFloor, t, this.immuneUntil, this.lagUntil, this.installUntil);
    }

    public Status withImmune(long t) {
        return new Status(this.invertedUntil, this.ghostUntil, this.ghostFloor, this.floatUntil, t, this.lagUntil, this.installUntil);
    }

    public Status withLag(long t) {
        return new Status(this.invertedUntil, this.ghostUntil, this.ghostFloor, this.floatUntil, this.immuneUntil, t, this.installUntil);
    }

    public Status withInstall(long t) {
        return new Status(this.invertedUntil, this.ghostUntil, this.ghostFloor, this.floatUntil, this.immuneUntil, this.lagUntil, t);
    }
}
