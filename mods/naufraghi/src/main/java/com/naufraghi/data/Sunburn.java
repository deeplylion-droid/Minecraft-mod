package com.naufraghi.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How burnt a player's skin is: {@code heat} 0..100 (25 reddened, 50 sunburnt, 75 sunstroke), whether
 * the sun is beating on them right now, and until when coconut oil and aloe protect them (game time).
 * Everybody knows it: the others see the red skin.
 */
public record Sunburn(int heat, boolean exposed, long oilUntil, long aloeUntil) {
    public static final int RED = 25;
    public static final int BURNT = 50;
    public static final int STROKE = 75;
    public static final int MAX = 100;
    public static final Sunburn NONE = new Sunburn(0, false, 0L, 0L);
    public static final Codec<Sunburn> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("heat", 0).forGetter(Sunburn::heat),
            Codec.BOOL.optionalFieldOf("exposed", false).forGetter(Sunburn::exposed),
            Codec.LONG.optionalFieldOf("oil_until", 0L).forGetter(Sunburn::oilUntil),
            Codec.LONG.optionalFieldOf("aloe_until", 0L).forGetter(Sunburn::aloeUntil)
    ).apply(i, Sunburn::new));
    public static final StreamCodec<ByteBuf, Sunburn> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Sunburn::heat, ByteBufCodecs.BOOL, Sunburn::exposed, ByteBufCodecs.VAR_LONG, Sunburn::oilUntil,
            ByteBufCodecs.VAR_LONG, Sunburn::aloeUntil, Sunburn::new);

    /** 0 fine, 1 reddened, 2 sunburnt, 3 sunstroke. */
    public int stage() {
        return stage(this.heat);
    }

    public static int stage(int heat) {
        return heat >= STROKE ? 3 : heat >= BURNT ? 2 : heat >= RED ? 1 : 0;
    }

    public boolean oiled(long now) {
        return now < this.oilUntil;
    }

    public boolean soothed(long now) {
        return now < this.aloeUntil;
    }
}
