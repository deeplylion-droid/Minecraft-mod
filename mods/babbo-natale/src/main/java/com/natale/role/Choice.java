package com.natale.role;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

/** A player's role ({@code -1} = none yet) and whether the choice is done. */
public record Choice(int role, boolean settled) {
    public static final Choice NONE = new Choice(-1, false);

    /** Saved by name, so reordering the roles later does not scramble old worlds. */
    public static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("role", "").forGetter(c -> c.get() == null ? "" : c.get().id()),
            Codec.BOOL.optionalFieldOf("settled", false).forGetter(Choice::settled)
    ).apply(i, (id, settled) -> {
        Role r = id.isEmpty() ? null : Role.byId(id);
        return new Choice(r == null ? -1 : r.ordinal(), settled && r != null);
    }));

    public static final StreamCodec<ByteBuf, Choice> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, c -> c.role() + 1,
            ByteBufCodecs.BOOL, Choice::settled,
            (r, s) -> new Choice(r - 1, s));

    public static Choice of(Role role) {
        return new Choice(role.ordinal(), true);
    }

    public @Nullable Role get() {
        return this.settled ? Role.byOrdinal(this.role) : null;
    }
}
