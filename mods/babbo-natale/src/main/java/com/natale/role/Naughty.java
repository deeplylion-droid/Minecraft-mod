package com.natale.role;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * On Santa's naughty list until game time {@code until} (0 = never was). Naughty elves get coal from
 * the gifts and a lump of coal next to their name. Saved, kept on death (death does not make you good).
 */
public record Naughty(long until) {
    public static final Naughty NONE = new Naughty(0);
    /** An elf who hurts Santa or another elf: five minutes on the list. */
    public static final int MISDEED_TICKS = 6000;
    /** Santa's own pen: ten minutes. */
    public static final int LIST_TICKS = 12000;

    public static final Codec<Naughty> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("until", 0L).forGetter(Naughty::until)
    ).apply(i, Naughty::new));
    public static final StreamCodec<ByteBuf, Naughty> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Naughty::until, Naughty::new);

    public boolean is(long now) {
        return now < this.until;
    }
}
