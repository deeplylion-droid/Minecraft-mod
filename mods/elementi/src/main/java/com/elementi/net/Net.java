package com.elementi.net;

import com.elementi.Elementi;
import com.elementi.element.Exclusive;
import com.elementi.power.Powers;
import com.elementi.rule.Bodies;
import com.elementi.rule.Exclusives;
import com.elementi.rule.Rules;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Every packet of the mod (the guide has its own: {@link com.elementi.guide.GuideNet}). */
public final class Net {
    private Net() {
    }

    // ------------------------------------------------------------------ server -> client

    /** One player of the match ({@code element} = -1: not yet). */
    public record Person(UUID id, String name, int element, boolean online, int powers, int denied, float pain, float dragon, int deaths, int exclusives) {
        static final StreamCodec<ByteBuf, Person> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Person::id,
                ByteBufCodecs.STRING_UTF8, Person::name,
                ByteBufCodecs.INT, Person::element,
                ByteBufCodecs.BOOL, Person::online,
                ByteBufCodecs.VAR_INT, Person::powers,
                ByteBufCodecs.VAR_INT, Person::denied,
                ByteBufCodecs.FLOAT, Person::pain,
                ByteBufCodecs.FLOAT, Person::dragon,
                ByteBufCodecs.VAR_INT, Person::deaths,
                ByteBufCodecs.VAR_INT, Person::exclusives,
                Person::new);
    }

    /**
     * The match (every two seconds and when something changes; the client counts on in between).
     *
     * @param phase  {@link com.elementi.game.MatchData.Phase}
     * @param locks  a bit for every {@link com.elementi.element.Exclusive} in force
     * @param prices a bit for every element whose price is on
     * @param powers a bit for every {@link com.elementi.element.Power} that is on
     * @param next   ticks to the next swap (-1 = there is none)
     */
    public record GameState(int phase, boolean paused, int elapsed, int locks, int prices, int powers, int next, List<Person> people)
            implements CustomPacketPayload {
        public static final Type<GameState> TYPE = new Type<>(Elementi.id("partita"));
        public static final StreamCodec<ByteBuf, GameState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GameState::phase,
                ByteBufCodecs.BOOL, GameState::paused,
                ByteBufCodecs.VAR_INT, GameState::elapsed,
                ByteBufCodecs.VAR_INT, GameState::locks,
                ByteBufCodecs.VAR_INT, GameState::prices,
                ByteBufCodecs.VAR_INT, GameState::powers,
                ByteBufCodecs.INT, GameState::next,
                Person.CODEC.apply(ByteBufCodecs.list()), GameState::people,
                GameState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One card on the table: whose it is, and (in a swap) whose element it was. */
    public record Card(UUID id, String name, int element, String from) {
        static final StreamCodec<ByteBuf, Card> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Card::id,
                ByteBufCodecs.STRING_UTF8, Card::name,
                ByteBufCodecs.VAR_INT, Card::element,
                ByteBufCodecs.STRING_UTF8, Card::from,
                Card::new);
    }

    /** The scene of the cards: dealt at the start, passed around when the elements are swapped. */
    public record Cards(List<Card> cards, boolean swap) implements CustomPacketPayload {
        public static final Type<Cards> TYPE = new Type<>(Elementi.id("carte"));
        public static final StreamCodec<ByteBuf, Cards> CODEC = StreamCodec.composite(
                Card.CODEC.apply(ByteBufCodecs.list()), Cards::cards,
                ByteBufCodecs.BOOL, Cards::swap,
                Cards::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show or hear now: see {@link Fx}. */
    public record Event(int kind, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(Elementi.id("evento"));
        public static final StreamCodec<ByteBuf, Event> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Event::kind,
                ByteBufCodecs.INT, Event::a,
                ByteBufCodecs.INT, Event::b,
                ByteBufCodecs.STRING_UTF8, Event::text,
                Event::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** An effect in the world: from one point to another ({@link Fx}); {@code who} = the entity it starts from, or -1. */
    public record Show(int kind, int who, float x, float y, float z, float tx, float ty, float tz, float size) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(Elementi.id("effetto"));
        public static final StreamCodec<ByteBuf, Show> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Show::kind,
                ByteBufCodecs.INT, Show::who,
                ByteBufCodecs.FLOAT, Show::x,
                ByteBufCodecs.FLOAT, Show::y,
                ByteBufCodecs.FLOAT, Show::z,
                ByteBufCodecs.FLOAT, Show::tx,
                ByteBufCodecs.FLOAT, Show::ty,
                ByteBufCodecs.FLOAT, Show::tz,
                ByteBufCodecs.FLOAT, Show::size,
                Show::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ client -> server

    /** Z (or Shift+Z). */
    public record Use(boolean second) implements CustomPacketPayload {
        public static final Type<Use> TYPE = new Type<>(Elementi.id("usa"));
        public static final StreamCodec<ByteBuf, Use> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Use::second, Use::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Air jumped in mid-air (his client moved him already). */
    public record AirJump() implements CustomPacketPayload {
        public static final AirJump INSTANCE = new AirJump();
        public static final Type<AirJump> TYPE = new Type<>(Elementi.id("salto"));
        public static final StreamCodec<ByteBuf, AirJump> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** His own client stopped him before the server could see it (a block he may not break): only to count it and to be heard. */
    public record Tried(int what) implements CustomPacketPayload {
        public static final Type<Tried> TYPE = new Type<>(Elementi.id("provato"));
        public static final StreamCodec<ByteBuf, Tried> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Tried::what, Tried::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(GameState.TYPE, GameState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Cards.TYPE, Cards.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE, Event.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Show.TYPE, Show.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Use.TYPE, Use.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AirJump.TYPE, AirJump.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Tried.TYPE, Tried.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Tried.TYPE, (payload, context) -> {
            Exclusive x = Exclusive.byOrdinal(payload.what());
            if (x != null && !Rules.can(context.player(), x)) {
                Exclusives.tried(context.player(), x, false);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(Use.TYPE, (payload, context) -> Powers.use(context.player(), payload.second()));
        ServerPlayNetworking.registerGlobalReceiver(AirJump.TYPE, (payload, context) -> Bodies.airJump(context.player()));
    }

    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void sendAll(MinecraftServer server, CustomPacketPayload payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            send(p, payload);
        }
    }
}
