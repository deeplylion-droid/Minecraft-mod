package com.claudetto.net;

import com.claudetto.Claudetto;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** The bot's skin (a PNG) for clients that have this mod: they draw it without asking Mojang. */
public record SkinPayload(UUID bot, byte[] png, boolean slim) implements CustomPacketPayload {
    public static final Type<SkinPayload> TYPE = new Type<>(Claudetto.id("skin"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkinPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SkinPayload::bot,
            ByteBufCodecs.byteArray(256 * 1024), SkinPayload::png,
            ByteBufCodecs.BOOL, SkinPayload::slim,
            SkinPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
