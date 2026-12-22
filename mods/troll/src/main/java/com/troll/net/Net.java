package com.troll.net;

import com.troll.Troll;
import com.troll.config.TrollConfig;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Optional;
import java.util.UUID;

/** Packets between the clients and the server. */
public final class Net {
    private Net() {
    }

    /** The king picked a power on the wheel (and the player he was looking at). */
    public record Cast(int power, Optional<UUID> target) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(Troll.id("cast"));
        public static final StreamCodec<ByteBuf, Cast> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cast::power, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Cast::target, Cast::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The king shows or hides his glitch form (the centre of the wheel). */
    public record Form() implements CustomPacketPayload {
        public static final Form INSTANCE = new Form();
        public static final Type<Form> TYPE = new Type<>(Troll.id("form"));
        public static final StreamCodec<ByteBuf, Form> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The character file, to every client. */
    public record Config(TrollConfig config) implements CustomPacketPayload {
        public static final Type<Config> TYPE = new Type<>(Troll.id("config"));
        public static final StreamCodec<ByteBuf, Config> CODEC = TrollConfig.STREAM_CODEC.map(Config::new, Config::config);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Something to see and hear: a power hitting someone, a swap point, the lag jumping back, the ghost
     * popping out, the antivirus blocking... {@code entity} is who it happens to (or -1), the position
     * where, {@code data} a small extra (the power, a count...).
     */
    public record Fx(int kind, int entity, double x, double y, double z, int data) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(Troll.id("fx"));
        public static final StreamCodec<ByteBuf, Fx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fx::kind, ByteBufCodecs.VAR_INT, Fx::entity,
                ByteBufCodecs.DOUBLE, Fx::x, ByteBufCodecs.DOUBLE, Fx::y, ByteBufCodecs.DOUBLE, Fx::z,
                ByteBufCodecs.VAR_INT, Fx::data, Fx::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Kinds of {@link Fx}. */
    public static final int HIT = 0;
    public static final int SWAP = 1;
    public static final int LAG_JUMP = 2;
    public static final int POP = 3;
    public static final int BLOCKED = 4;
    public static final int DECOY_SPAWN = 5;
    public static final int DECOY_VANISH = 6;
    public static final int INVIS_ON = 7;
    public static final int INVIS_OFF = 8;
    public static final int FORM_ON = 9;
    public static final int FORM_OFF = 10;
    public static final int CLEANED = 11;
    public static final int IMMUNE = 12;
    public static final int CROWNED = 13;
    public static final int SHUFFLED = 14;
    public static final int CLEAN_HIT = 15;

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(Cast.TYPE, Cast.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Form.TYPE, Form.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Config.TYPE, Config.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
    }
}
