package com.limiti.limit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's limit ({@code -1} = none) and whether the choice is done. {@code settled} is false until
 * the player has picked (or an operator decided for them).
 */
public record Choice(int limit, boolean settled) {
    public static final Choice NONE = new Choice(-1, false);

    /** Saved by name, so reordering the limits later does not scramble old worlds. */
    public static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("limit", "").forGetter(c -> c.get() == null ? "" : c.get().id()),
            Codec.BOOL.optionalFieldOf("settled", false).forGetter(Choice::settled)
    ).apply(i, (id, settled) -> {
        Limit l = id.isEmpty() ? null : Limit.byId(id);
        return new Choice(l == null ? -1 : l.ordinal(), settled);
    }));

    public static final StreamCodec<ByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, c -> c.limit() + 1,
            ByteBufCodecs.BOOL, Choice::settled,
            (l, s) -> new Choice(l - 1, s));

    public Limit get() {
        return Limit.byOrdinal(this.limit);
    }

    public boolean is(Limit limit) {
        return this.limit == limit.ordinal();
    }
}
