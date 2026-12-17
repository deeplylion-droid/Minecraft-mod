package com.prigioni.net;

import com.prigioni.Prigioni;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Every packet of the mod. */
public final class Net {
    private Net() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payload(String name) {
        return new CustomPacketPayload.Type<>(Prigioni.id(name));
    }

    /** Server to client: choose your card now. The lists: who already is a director / prisoner of each side. */
    public record OpenChooser(List<String> poorDirectors, List<String> richDirectors, List<String> poorPrisoners, List<String> richPrisoners)
            implements CustomPacketPayload {
        public static final Type<OpenChooser> TYPE = payload("open_chooser");
        public static final StreamCodec<ByteBuf, OpenChooser> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), OpenChooser::poorDirectors,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), OpenChooser::richDirectors,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), OpenChooser::poorPrisoners,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), OpenChooser::richPrisoners,
                OpenChooser::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the card picked (0 poor director, 1 rich director, 2 poor prisoner, 3 rich prisoner). */
    public record Choose(int card) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = payload("choose");
        public static final StreamCodec<ByteBuf, Choose> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choose::card, Choose::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to everybody: the state of both prisons (index 0 poor, 1 rich). {@code flags}: see {@link Sync};
     * {@code progress}: the building in course (0..1, or -1); {@code eta}: ticks to the bus (-1 = none).
     */
    public record State(boolean built, BlockPos origin, int facing, List<Integer> tiers, List<Long> cash, List<Long> earned, List<Integer> prisoners,
                        List<Integer> capacity, List<Integer> supers, List<Integer> anger, List<Integer> flags, List<Float> progress, List<Integer> eta,
                        List<Integer> guards) implements CustomPacketPayload {
        public static final Type<State> TYPE = payload("state");
        private static final StreamCodec<ByteBuf, List<Integer>> INTS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4));
        private static final StreamCodec<ByteBuf, List<Long>> LONGS = ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(4));
        private static final StreamCodec<ByteBuf, List<Float>> FLOATS = ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(4));
        public static final StreamCodec<ByteBuf, State> CODEC = new StreamCodec<>() {
            @Override
            public State decode(ByteBuf buf) {
                return new State(ByteBufCodecs.BOOL.decode(buf), BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), INTS.decode(buf),
                        LONGS.decode(buf), LONGS.decode(buf), INTS.decode(buf), INTS.decode(buf), INTS.decode(buf), INTS.decode(buf), INTS.decode(buf),
                        FLOATS.decode(buf), INTS.decode(buf), INTS.decode(buf));
            }

            @Override
            public void encode(ByteBuf buf, State s) {
                ByteBufCodecs.BOOL.encode(buf, s.built);
                BlockPos.STREAM_CODEC.encode(buf, s.origin);
                ByteBufCodecs.VAR_INT.encode(buf, s.facing);
                INTS.encode(buf, s.tiers);
                LONGS.encode(buf, s.cash);
                LONGS.encode(buf, s.earned);
                INTS.encode(buf, s.prisoners);
                INTS.encode(buf, s.capacity);
                INTS.encode(buf, s.supers);
                INTS.encode(buf, s.anger);
                INTS.encode(buf, s.flags);
                FLOATS.encode(buf, s.progress);
                INTS.encode(buf, s.eta);
                INTS.encode(buf, s.guards);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to clients: a big banner across the screen ({@code key} translated with {@code args}; "@key" args are
     * translated too), in {@code colour}, for {@code ticks}. {@code side}: only the players of that side see it (-1 all).
     */
    public record Banner(String key, List<String> args, int colour, int ticks, int sound) implements CustomPacketPayload {
        public static final Type<Banner> TYPE = payload("banner");
        public static final StreamCodec<ByteBuf, Banner> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Banner::key, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8)), Banner::args,
                ByteBufCodecs.INT, Banner::colour, ByteBufCodecs.VAR_INT, Banner::ticks, ByteBufCodecs.VAR_INT, Banner::sound, Banner::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to clients: a text that rises from a point (money, "+1 detenuto", names...). */
    public record Popup(double x, double y, double z, String text, int colour, int ticks) implements CustomPacketPayload {
        public static final Type<Popup> TYPE = payload("popup");
        public static final StreamCodec<ByteBuf, Popup> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Popup::x, ByteBufCodecs.DOUBLE, Popup::y, ByteBufCodecs.DOUBLE, Popup::z, ByteBufCodecs.STRING_UTF8, Popup::text,
                ByteBufCodecs.INT, Popup::colour, ByteBufCodecs.VAR_INT, Popup::ticks, Popup::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to clients: words above an entity's head for {@code ticks} ({@code key} translated, args like the
     * banner). {@code style}: 0 talk, 1 shout, 2 thought.
     */
    public record Bubble(int entity, String key, List<String> args, int ticks, int style) implements CustomPacketPayload {
        public static final Type<Bubble> TYPE = payload("bubble");
        public static final StreamCodec<ByteBuf, Bubble> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Bubble::entity, ByteBufCodecs.STRING_UTF8, Bubble::key,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8)), Bubble::args, ByteBufCodecs.VAR_INT, Bubble::ticks,
                ByteBufCodecs.VAR_INT, Bubble::style, Bubble::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to clients: something to see ({@code kind}, see util.Fx), on an entity (or -1), at x y z, with a value. */
    public record Fx(int kind, int entity, int other, float x, float y, float z, float value) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = payload("fx");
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

    /** Server to a director: open the terminal of your prison. */
    public record OpenTerminal(int side, long repairCost, int missing) implements CustomPacketPayload {
        public static final Type<OpenTerminal> TYPE = payload("open_terminal");
        public static final StreamCodec<ByteBuf, OpenTerminal> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenTerminal::side, ByteBufCodecs.VAR_LONG, OpenTerminal::repairCost, ByteBufCodecs.VAR_INT, OpenTerminal::missing,
                OpenTerminal::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: a button of the terminal (0 upgrade, 1 repair, 2 withdraw {@code amount}). */
    public record TerminalAction(int action, long amount) implements CustomPacketPayload {
        public static final Type<TerminalAction> TYPE = payload("terminal_action");
        public static final StreamCodec<ByteBuf, TerminalAction> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TerminalAction::action, ByteBufCodecs.VAR_LONG, TerminalAction::amount, TerminalAction::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to a player: open the market (Tonino's counter). */
    public record OpenShop(int side) implements CustomPacketPayload {
        public static final Type<OpenShop> TYPE = payload("open_shop");
        public static final StreamCodec<ByteBuf, OpenShop> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenShop::side, OpenShop::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: buy offer {@code index} ({@code sell} true: sell the item in hand instead). */
    public record ShopAction(int index, boolean sell) implements CustomPacketPayload {
        public static final Type<ShopAction> TYPE = payload("shop_action");
        public static final StreamCodec<ByteBuf, ShopAction> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ShopAction::index, ByteBufCodecs.BOOL, ShopAction::sell, ShopAction::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: an app of the phone ({@code app} see phone.Phone), with a number and two texts. */
    public record PhoneAction(int app, int number, String text, String text2) implements CustomPacketPayload {
        public static final Type<PhoneAction> TYPE = payload("phone_action");
        public static final StreamCodec<ByteBuf, PhoneAction> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PhoneAction::app, ByteBufCodecs.VAR_INT, PhoneAction::number, ByteBufCodecs.stringUtf8(64), PhoneAction::text,
                ByteBufCodecs.stringUtf8(200), PhoneAction::text2, PhoneAction::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to a director: the cameras of the prison (positions and where they look), to watch them. */
    public record Cameras(List<BlockPos> positions, List<Integer> facings) implements CustomPacketPayload {
        public static final Type<Cameras> TYPE = payload("cameras");
        public static final StreamCodec<ByteBuf, Cameras> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), Cameras::positions, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)), Cameras::facings,
                Cameras::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to a player: the phone rings ({@code caller} the name shown, {@code message} what they hear when they answer). */
    public record Call(String caller, String message) implements CustomPacketPayload {
        public static final Type<Call> TYPE = payload("call");
        public static final StreamCodec<ByteBuf, Call> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Call::caller, ByteBufCodecs.stringUtf8(200), Call::message, Call::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the prisoner player's key (Z): a shout that makes the prisoners nearby angrier. */
    public record Shout() implements CustomPacketPayload {
        public static final Type<Shout> TYPE = payload("shout");
        public static final StreamCodec<ByteBuf, Shout> CODEC = StreamCodec.unit(new Shout());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(OpenChooser.TYPE, OpenChooser.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Choose.TYPE, Choose.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Banner.TYPE, Banner.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Popup.TYPE, Popup.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Bubble.TYPE, Bubble.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenTerminal.TYPE, OpenTerminal.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(TerminalAction.TYPE, TerminalAction.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenShop.TYPE, OpenShop.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ShopAction.TYPE, ShopAction.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PhoneAction.TYPE, PhoneAction.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Cameras.TYPE, Cameras.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Call.TYPE, Call.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Shout.TYPE, Shout.CODEC);
    }
}
