package com.poliziotti.net;

import com.poliziotti.Poliziotti;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Every packet of the mod. */
public final class Net {
    private Net() {
    }

    /** Server to client: choose your cop now. {@code poor}/{@code rich}: who already is one. */
    public record OpenChooser(List<String> poor, List<String> rich) implements CustomPacketPayload {
        public static final Type<OpenChooser> TYPE = new Type<>(Poliziotti.id("open_chooser"));
        public static final StreamCodec<ByteBuf, OpenChooser> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), OpenChooser::poor,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), OpenChooser::rich,
                OpenChooser::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the cop picked in the chooser (tier ordinal). */
    public record Choose(int tier) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(Poliziotti.id("choose"));
        public static final StreamCodec<ByteBuf, Choose> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choose::tier, Choose::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to clients: words above an entity's head for {@code ticks}. {@code key} is a translation key
     * (args: "@key" = translated, anything else literal); {@code style} see client.fx.Bubbles.
     */
    public record Bubble(int entity, String key, List<String> args, int ticks, int style) implements CustomPacketPayload {
        public static final Type<Bubble> TYPE = new Type<>(Poliziotti.id("bubble"));
        public static final StreamCodec<ByteBuf, Bubble> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Bubble::entity, ByteBufCodecs.STRING_UTF8, Bubble::key,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8)), Bubble::args, ByteBufCodecs.VAR_INT, Bubble::ticks,
                ByteBufCodecs.VAR_INT, Bubble::style, Bubble::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to a cop with a radio: a crime ({@code crime} = CrimeKind ordinal) at x y z. {@code exact}: the
     * golden radio (precise place and distance); otherwise the tin cans (only roughly which way, garbled).
     */
    public record Alert(int crime, double x, double y, double z, boolean exact) implements CustomPacketPayload {
        public static final Type<Alert> TYPE = new Type<>(Poliziotti.id("alert"));
        public static final StreamCodec<ByteBuf, Alert> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Alert::crime, ByteBufCodecs.DOUBLE, Alert::x, ByteBufCodecs.DOUBLE, Alert::y, ByteBufCodecs.DOUBLE, Alert::z,
                ByteBufCodecs.BOOL, Alert::exact, Alert::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to the scanner's owner: the crooks glow red, the suspects orange, through the walls, for {@code ticks}. */
    public record Scan(List<Integer> crooks, List<Integer> suspects, int ticks) implements CustomPacketPayload {
        public static final Type<Scan> TYPE = new Type<>(Poliziotti.id("scan"));
        public static final StreamCodec<ByteBuf, Scan> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(512)), Scan::crooks, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(512)), Scan::suspects,
                ByteBufCodecs.VAR_INT, Scan::ticks, Scan::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to clients: something to see and hear ({@code kind}, see util.Fx), on entity {@code entity}
     * (or -1), at x y z, with a number {@code value} and a second entity {@code other} (or -1).
     */
    public record Fx(int kind, int entity, int other, float x, float y, float z, float value) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(Poliziotti.id("fx"));
        public static final StreamCodec<ByteBuf, Fx> CODEC = new StreamCodec<>() {
            @Override
            public Fx decode(ByteBuf buf) {
                return new Fx(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf) - 1, ByteBufCodecs.VAR_INT.decode(buf) - 1,
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
            }

            @Override
            public void encode(ByteBuf buf, Fx fx) {
                ByteBufCodecs.VAR_INT.encode(buf, fx.kind);
                ByteBufCodecs.VAR_INT.encode(buf, fx.entity + 1);
                ByteBufCodecs.VAR_INT.encode(buf, fx.other + 1);
                buf.writeFloat(fx.x);
                buf.writeFloat(fx.y);
                buf.writeFloat(fx.z);
                buf.writeFloat(fx.value);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(OpenChooser.TYPE, OpenChooser.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Choose.TYPE, Choose.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Bubble.TYPE, Bubble.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Alert.TYPE, Alert.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Scan.TYPE, Scan.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
    }
}
