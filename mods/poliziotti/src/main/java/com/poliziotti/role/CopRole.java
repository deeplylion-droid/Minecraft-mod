package com.poliziotti.role;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

/**
 * Which cop a player is ({@code -1} = none) and whether the choice is done. Settled with no tier =
 * not a cop at all (somebody filming, set with the command).
 */
public record CopRole(int tier, boolean settled) {
    public static final CopRole NONE = new CopRole(-1, false);

    /** Saved by name, so reordering the tiers later does not scramble old worlds. */
    public static final Codec<CopRole> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("tier", "").forGetter(c -> c.get() == null ? "" : c.get().id()),
            Codec.BOOL.optionalFieldOf("settled", false).forGetter(CopRole::settled)
    ).apply(i, (id, settled) -> {
        Tier t = id.isEmpty() ? null : Tier.byId(id);
        return new CopRole(t == null ? -1 : t.ordinal(), settled);
    }));

    public static final StreamCodec<ByteBuf, CopRole> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, c -> c.tier() + 1,
            ByteBufCodecs.BOOL, CopRole::settled,
            (t, s) -> new CopRole(t - 1, s));

    public static CopRole of(@Nullable Tier tier) {
        return new CopRole(tier == null ? -1 : tier.ordinal(), true);
    }

    public @Nullable Tier get() {
        return this.settled ? Tier.byOrdinal(this.tier) : null;
    }
}
