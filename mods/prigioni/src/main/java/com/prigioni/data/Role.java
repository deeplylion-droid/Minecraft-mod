package com.prigioni.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

/**
 * What a player is: the director of a prison or one of its prisoners ({@code side} -1 = nothing), and whether
 * the choice is done. Settled with no side = neither (somebody filming, set with the command).
 */
public record Role(int sideIndex, boolean prisoner, boolean settled) {
    public static final Role NONE = new Role(-1, false, false);

    public static final Codec<Role> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("side", "").forGetter(r -> r.side() == null ? "" : r.side().id()),
            Codec.BOOL.optionalFieldOf("prisoner", false).forGetter(Role::prisoner),
            Codec.BOOL.optionalFieldOf("settled", false).forGetter(Role::settled)
    ).apply(i, (id, prisoner, settled) -> {
        Side s = id.isEmpty() ? null : Side.byId(id);
        return new Role(s == null ? -1 : s.ordinal(), prisoner, settled);
    }));

    public static final StreamCodec<ByteBuf, Role> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, r -> r.sideIndex + 1,
            ByteBufCodecs.BOOL, Role::prisoner,
            ByteBufCodecs.BOOL, Role::settled,
            (s, p, set) -> new Role(s - 1, p, set));

    public static Role director(Side side) {
        return new Role(side.ordinal(), false, true);
    }

    public static Role prisoner(Side side) {
        return new Role(side.ordinal(), true, true);
    }

    public static Role nobody() {
        return new Role(-1, false, true);
    }

    /** The side (null when not chosen, or chosen nothing). */
    public @Nullable Side side() {
        return this.settled ? Side.byOrdinal(this.sideIndex) : null;
    }

    public boolean isDirector() {
        return this.side() != null && !this.prisoner;
    }

    public boolean isPrisoner() {
        return this.side() != null && this.prisoner;
    }

    /** The card of the chooser: 0 poor director, 1 rich director, 2 poor prisoner, 3 rich prisoner. */
    public int card() {
        Side s = this.side();
        return s == null ? -1 : s.ordinal() + (this.prisoner ? 2 : 0);
    }

    public static @Nullable Role ofCard(int card) {
        if (card < 0 || card > 3) {
            return null;
        }
        Side s = Side.ALL[card % 2];
        return card >= 2 ? prisoner(s) : director(s);
    }
}
