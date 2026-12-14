package com.tsunami.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A ride on the elevator's light beam: from the feet at {@code from} to {@code to}, starting at game time
 * {@code start} and lasting {@code ticks}. The rider's client moves the rider; everybody sees the beam.
 */
public record Trip(double x, double z, int from, int to, long start, int ticks) {
    /** The pads stay open a little longer than the ride, so the last tick never lands inside one. */
    public static final int GRACE = 10;

    public static final StreamCodec<ByteBuf, Trip> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public Trip decode(ByteBuf buf) {
            return new Trip(buf.readDouble(), buf.readDouble(), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_LONG.decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
        }

        @Override
        public void encode(ByteBuf buf, Trip t) {
            buf.writeDouble(t.x());
            buf.writeDouble(t.z());
            ByteBufCodecs.VAR_INT.encode(buf, t.from());
            ByteBufCodecs.VAR_INT.encode(buf, t.to());
            ByteBufCodecs.VAR_LONG.encode(buf, t.start());
            ByteBufCodecs.VAR_INT.encode(buf, t.ticks());
        }
    };

    public boolean active(long now) {
        return now >= this.start - 1 && now <= this.start + this.ticks + GRACE;
    }

    public boolean moving(double now) {
        return now >= this.start && now <= this.start + this.ticks;
    }

    /** Feet height at time t (ticks, with the partial tick): smooth start and stop. */
    public double y(double t) {
        double k = Math.max(0.0, Math.min(1.0, (t - this.start) / Math.max(1, this.ticks)));
        double e = k * k * (3.0 - 2.0 * k);
        return this.from + (this.to - this.from) * e;
    }
}
