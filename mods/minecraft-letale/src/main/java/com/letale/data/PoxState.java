package com.letale.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Chickenpox, on the server: {@code immune} after having had it (for the whole live, as in real life),
 * the hidden incubation until {@code incubateUntil} (0 = none) caught from {@code from}, and whether the
 * rash has come out in this attempt (who had it, even for a moment, is immune from then on).
 */
public record PoxState(boolean immune, long incubateUntil, String from, boolean rash) {
    public static final PoxState NONE = new PoxState(false, 0L, "", false);

    public static final Codec<PoxState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("immune", false).forGetter(PoxState::immune),
            Codec.LONG.optionalFieldOf("incubate_until", 0L).forGetter(PoxState::incubateUntil),
            Codec.STRING.optionalFieldOf("from", "").forGetter(PoxState::from),
            Codec.BOOL.optionalFieldOf("rash", false).forGetter(PoxState::rash)
    ).apply(i, PoxState::new));

    public boolean incubating() {
        return this.incubateUntil > 0L;
    }
}
