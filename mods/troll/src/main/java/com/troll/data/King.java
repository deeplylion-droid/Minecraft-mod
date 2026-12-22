package com.troll.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The king's own state: is he the king, is his glitch form showing (crown and corrupted pixels), until
 * when he is invisible, and how many antivirus hits he took in the finale. Saved and kept on death.
 */
public record King(boolean king, boolean form, long invisibleUntil, int hits) {
    public static final King NONE = new King(false, false, 0L, 0);

    public static final Codec<King> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("king", false).forGetter(King::king),
            Codec.BOOL.optionalFieldOf("form", false).forGetter(King::form),
            Codec.LONG.optionalFieldOf("invisible_until", 0L).forGetter(King::invisibleUntil),
            Codec.INT.optionalFieldOf("hits", 0).forGetter(King::hits)
    ).apply(i, King::new));

    public static final StreamCodec<ByteBuf, King> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, King::king,
            ByteBufCodecs.BOOL, King::form,
            ByteBufCodecs.VAR_LONG, King::invisibleUntil,
            ByteBufCodecs.VAR_INT, King::hits,
            King::new);

    public boolean invisible(long now) {
        return this.king && now < this.invisibleUntil;
    }

    public King withForm(boolean f) {
        return new King(this.king, f, this.invisibleUntil, this.hits);
    }

    public King withInvisibleUntil(long t) {
        return new King(this.king, this.form, t, this.hits);
    }

    public King withHits(int h) {
        return new King(this.king, this.form, this.invisibleUntil, h);
    }
}
