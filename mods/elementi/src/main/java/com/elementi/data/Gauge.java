package com.elementi.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * For the player's own screen: when the two powers are ready again (game time, and how long the recharge is), and the
 * bar of his price, 0-100 (-1 = nothing to show): fire's warmth, water's dampness, thunder's charge, gas's pressure.
 */
public record Gauge(long ready1, int total1, long ready2, int total2, int bar) {
    public static final Gauge NONE = new Gauge(0L, 1, 0L, 1, -1);

    public static final StreamCodec<ByteBuf, Gauge> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Gauge::ready1,
            ByteBufCodecs.VAR_INT, Gauge::total1,
            ByteBufCodecs.VAR_LONG, Gauge::ready2,
            ByteBufCodecs.VAR_INT, Gauge::total2,
            ByteBufCodecs.INT, Gauge::bar,
            Gauge::new);

    public Gauge used(boolean second, long until, int total) {
        return second ? new Gauge(this.ready1, this.total1, until, Math.max(1, total), this.bar)
                : new Gauge(until, Math.max(1, total), this.ready2, this.total2, this.bar);
    }

    public Gauge bar(int bar) {
        return new Gauge(this.ready1, this.total1, this.ready2, this.total2, bar);
    }

    public long ready(boolean second) {
        return second ? this.ready2 : this.ready1;
    }

    public int total(boolean second) {
        return second ? this.total2 : this.total1;
    }
}
