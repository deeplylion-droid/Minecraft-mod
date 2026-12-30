package com.vincoli.net;

import com.vincoli.Vincoli;
import com.vincoli.rule.Gates;
import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Action;
import com.vincoli.vincolo.Vincolo;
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

/** Every packet of the mod (the guide has its own: {@link com.vincoli.guide.GuideNet}). */
public final class Net {
    private Net() {
    }

    // ------------------------------------------------------------------ server -> client

    /**
     * One player with something to say in the lists.
     *
     * @param mask  everything he has now
     * @param cover the name of whom he stands in for ("" = nobody)
     * @param work  what he did, for each {@link Action}
     */
    public record Person(UUID id, String name, int mask, boolean online, String cover, List<Integer> work, int denied, float dragon, int deaths) {
        static final StreamCodec<ByteBuf, Person> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Person::id,
                ByteBufCodecs.STRING_UTF8, Person::name,
                ByteBufCodecs.VAR_INT, Person::mask,
                ByteBufCodecs.BOOL, Person::online,
                ByteBufCodecs.STRING_UTF8, Person::cover,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Person::work,
                ByteBufCodecs.VAR_INT, Person::denied,
                ByteBufCodecs.FLOAT, Person::dragon,
                ByteBufCodecs.VAR_INT, Person::deaths,
                Person::new);

        public int total() {
            int n = 0;
            for (int w : this.work) {
                n += w;
            }
            return n;
        }
    }

    /**
     * The match (every two seconds and when something changes; the client counts on in between).
     *
     * @param phase {@link com.vincoli.game.MatchData.Phase}
     * @param jobs  the jobs somebody has (bits)
     * @param next  ticks to the next change (-1 = there is none)
     * @param rope  blocks of rope for who is tied to somebody
     * @param mouse the mouse is upside down too, for who has everything upside down
     * @param ties  who is tied to whom: one, his friend, another one, his friend...
     */
    public record GameState(int phase, boolean paused, int elapsed, int jobs, int next, float rope, boolean mouse, List<UUID> ties, List<Person> people)
            implements CustomPacketPayload {
        public static final Type<GameState> TYPE = new Type<>(Vincoli.id("partita"));
        public static final StreamCodec<ByteBuf, GameState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GameState::phase,
                ByteBufCodecs.BOOL, GameState::paused,
                ByteBufCodecs.VAR_INT, GameState::elapsed,
                ByteBufCodecs.VAR_INT, GameState::jobs,
                ByteBufCodecs.INT, GameState::next,
                ByteBufCodecs.FLOAT, GameState::rope,
                ByteBufCodecs.BOOL, GameState::mouse,
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), GameState::ties,
                Person.CODEC.apply(ByteBufCodecs.list()), GameState::people,
                GameState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One card on the table: whose it is, what it says, and (when they change hands) whose it was. */
    public record Card(UUID id, String name, int mask, String from) {
        static final StreamCodec<ByteBuf, Card> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Card::id,
                ByteBufCodecs.STRING_UTF8, Card::name,
                ByteBufCodecs.VAR_INT, Card::mask,
                ByteBufCodecs.STRING_UTF8, Card::from,
                Card::new);
    }

    /** The scene of the cards: dealt at the start, changed every few minutes. */
    public record Cards(List<Card> cards, boolean change) implements CustomPacketPayload {
        public static final Type<Cards> TYPE = new Type<>(Vincoli.id("carte"));
        public static final StreamCodec<ByteBuf, Cards> CODEC = StreamCodec.composite(
                Card.CODEC.apply(ByteBufCodecs.list()), Cards::cards,
                ByteBufCodecs.BOOL, Cards::change,
                Cards::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show or hear now: see {@link Fx}. */
    public record Event(int kind, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(Vincoli.id("evento"));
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

    // ------------------------------------------------------------------ client -> server

    /**
     * His own client stopped him before the server could see it: only to count it and to be heard.
     *
     * @param what the {@link Action}, or {@link Gates#OTHER} plus the {@link Vincolo}
     */
    public record Tried(int what) implements CustomPacketPayload {
        public static final Type<Tried> TYPE = new Type<>(Vincoli.id("provato"));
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
        PayloadTypeRegistry.serverboundPlay().register(Tried.TYPE, Tried.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Tried.TYPE, (payload, context) -> {
            ServerPlayer p = context.player();
            Action a = Action.byOrdinal(payload.what());
            Vincolo v = Vincolo.byOrdinal(payload.what() - Gates.OTHER);
            if (a != null ? !Rules.can(p, a) : v != null && Rules.has(p, v)) {
                Gates.tried(p, payload.what(), false);
            }
        });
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
