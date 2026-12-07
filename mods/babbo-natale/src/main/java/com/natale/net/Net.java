package com.natale.net;

import com.natale.Natale;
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

    /**
     * Server to client: pick your role now. {@code blocked} = roles you cannot pick (bit = ordinal);
     * {@code holders} = for each role, who already has it.
     */
    public record OpenChooser(int blocked, List<String> holders) implements CustomPacketPayload {
        public static final Type<OpenChooser> TYPE = new Type<>(Natale.id("open_chooser"));
        public static final StreamCodec<ByteBuf, OpenChooser> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenChooser::blocked,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OpenChooser::holders,
                OpenChooser::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the role picked in the chooser. */
    public record Choose(int role) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(Natale.id("choose"));
        public static final StreamCodec<ByteBuf, Choose> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choose::role, Choose::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: a power key was pressed (see server.Powers). */
    public record Power(int power) implements CustomPacketPayload {
        public static final Type<Power> TYPE = new Type<>(Natale.id("power"));
        public static final StreamCodec<ByteBuf, Power> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Power::power, Power::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to clients: something to see and hear ({@code kind}, see client.fx.Fx), on entity {@code entity}
     * (or -1), at x y z, with a number {@code value} and a second entity {@code other} (or -1).
     */
    public record Fx(int kind, int entity, int other, float x, float y, float z, float value) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(Natale.id("fx"));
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
        PayloadTypeRegistry.serverboundPlay().register(Power.TYPE, Power.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
    }
}
