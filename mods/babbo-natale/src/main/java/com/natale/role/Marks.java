package com.natale.role;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What everybody must see on a player right now (game time of each event, 0 = never): Santa's red
 * handprint on an elf's bottom, a poke in Santa's belly (it wobbles), Santa's HO HO HO (arms up), an elf's
 * glittery fart, and when the role power is ready again. Not saved: it is all over in a minute anyway.
 */
public record Marks(long spankedAt, long pokedAt, long hoAt, long fartAt, long powerReadyAt) {
    public static final Marks NONE = new Marks(0, 0, 0, 0, 0);

    /** How long the handprint stays (ticks). */
    public static final int HANDPRINT_TICKS = 1200;
    public static final int POKE_TICKS = 24;
    public static final int HO_TICKS = 44;
    public static final int FART_TICKS = 16;

    public static final StreamCodec<ByteBuf, Marks> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Marks::spankedAt,
            ByteBufCodecs.VAR_LONG, Marks::pokedAt,
            ByteBufCodecs.VAR_LONG, Marks::hoAt,
            ByteBufCodecs.VAR_LONG, Marks::fartAt,
            ByteBufCodecs.VAR_LONG, Marks::powerReadyAt,
            Marks::new);

    public Marks withSpanked(long t) {
        return new Marks(t, this.pokedAt, this.hoAt, this.fartAt, this.powerReadyAt);
    }

    public Marks withPoked(long t) {
        return new Marks(this.spankedAt, t, this.hoAt, this.fartAt, this.powerReadyAt);
    }

    public Marks withHo(long t) {
        return new Marks(this.spankedAt, this.pokedAt, t, this.fartAt, this.powerReadyAt);
    }

    public Marks withFart(long t) {
        return new Marks(this.spankedAt, this.pokedAt, this.hoAt, t, this.powerReadyAt);
    }

    public Marks withPowerReadyAt(long t) {
        return new Marks(this.spankedAt, this.pokedAt, this.hoAt, this.fartAt, t);
    }

    /** Ticks since an event (a huge number if it never happened or the clock went back). */
    public static long since(long at, long now) {
        return at <= 0 || now < at ? Long.MAX_VALUE : now - at;
    }

    public boolean handprint(long now) {
        return since(this.spankedAt, now) < HANDPRINT_TICKS;
    }
}
