package com.chiride.net;

import com.chiride.ChiRide;
import com.chiride.game.Ghosts;
import com.chiride.game.Var;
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

/** Every packet of the mod (the guide has its own: {@link com.chiride.guide.GuideNet}). */
public final class Net {
    private Net() {
    }

    // ------------------------------------------------------------------ server -> client

    /** How it is going for one player: laughs that counted and that were forgiven, accusations right and wrong, longest time without a laugh (seconds). */
    public record Score(int laughs, int forgiven, int spied, int wrong, int calm, int outAt) {
        static final StreamCodec<ByteBuf, Score> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Score::laughs,
                ByteBufCodecs.VAR_INT, Score::forgiven,
                ByteBufCodecs.VAR_INT, Score::spied,
                ByteBufCodecs.VAR_INT, Score::wrong,
                ByteBufCodecs.VAR_INT, Score::calm,
                ByteBufCodecs.VAR_INT, Score::outAt,
                Score::new);
    }

    /** One player who must not laugh. {@code pieces} = how much of the clown is on him. */
    public record Person(UUID id, String name, int flags, int hearts, int pieces, int cards, Score score) {
        static final StreamCodec<ByteBuf, Person> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Person::id,
                ByteBufCodecs.STRING_UTF8, Person::name,
                ByteBufCodecs.VAR_INT, Person::flags,
                ByteBufCodecs.VAR_INT, Person::hearts,
                ByteBufCodecs.VAR_INT, Person::pieces,
                ByteBufCodecs.VAR_INT, Person::cards,
                Score.CODEC, Person::score,
                Person::new);

        public boolean is(int flag) {
            return (this.flags & flag) != 0;
        }
    }

    public static final int ONLINE = 1;
    /** No hearts left: a ghost clown. */
    public static final int OUT = 2;
    public static final int WINNER = 4;
    /** Nothing has ever come from his microphone. */
    public static final int MUTE = 8;

    /** The temptation that is on ({@code kind} -1 = none), and for how many ticks more. */
    public record Tempt(int kind, int left, int all) {
        static final StreamCodec<ByteBuf, Tempt> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Tempt::kind,
                ByteBufCodecs.VAR_INT, Tempt::left,
                ByteBufCodecs.VAR_INT, Tempt::all,
                Tempt::new);
    }

    /**
     * The match: when something changes, and every two seconds (the client counts on in between).
     *
     * @param phase {@link com.chiride.game.MatchData.Phase}
     * @param flags {@link #PAUSED}, {@link #TRIAL}...
     * @param ghost ticks before this player, if he is a ghost, can call a temptation
     */
    public record State(int phase, int flags, int elapsed, int hearts, int ghost, Tempt tempt, List<Person> people) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ChiRide.id("stato"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::phase,
                ByteBufCodecs.VAR_INT, State::flags,
                ByteBufCodecs.VAR_INT, State::elapsed,
                ByteBufCodecs.VAR_INT, State::hearts,
                ByteBufCodecs.VAR_INT, State::ghost,
                Tempt.CODEC, State::tempt,
                Person.CODEC.apply(ByteBufCodecs.list()), State::people,
                State::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static final int PAUSED = 1;
    /** /risate prova: laughs are shown and cost nothing. */
    public static final int TRIAL = 2;
    /** The voice chat is there. */
    public static final int VOICE = 4;
    public static final int ACCUSE = 8;
    /** The dragon is dead. */
    public static final int DRAGON = 16;

    /** How near each is to laughing, in the order of the players of the last {@link State}: 0-100, plus 128 if he is talking. */
    public record Meters(byte[] values) implements CustomPacketPayload {
        public static final Type<Meters> TYPE = new Type<>(ChiRide.id("risometro"));
        public static final StreamCodec<ByteBuf, Meters> CODEC = StreamCodec.composite(ByteBufCodecs.byteArray(64), Meters::values, Meters::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * The VAR opens.
     *
     * @param who who laughed (or is said to have)
     * @param accuser who says so ({@link Fx#NOBODY} = the mod heard it)
     * @param percent how sure the mod is, 0-100 (-1 = it does not know)
     * @param play ticks of the recording (0 = there is none), which begins {@link Var#LEAD} ticks from now
     * @param vote ticks in which it is possible to vote (0 = no vote)
     * @param needed how many votes it takes
     * @param shape how loud each piece of the recording is
     */
    public record Case(UUID who, UUID accuser, int percent, int play, int vote, int needed, byte[] shape) implements CustomPacketPayload {
        public static final Type<Case> TYPE = new Type<>(ChiRide.id("var"));
        public static final StreamCodec<ByteBuf, Case> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Case::who,
                UUIDUtil.STREAM_CODEC, Case::accuser,
                ByteBufCodecs.INT, Case::percent,
                ByteBufCodecs.VAR_INT, Case::play,
                ByteBufCodecs.VAR_INT, Case::vote,
                ByteBufCodecs.VAR_INT, Case::needed,
                ByteBufCodecs.byteArray(256), Case::shape,
                Case::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show or hear now: see {@link Fx}. */
    public record Event(int kind, UUID who, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(ChiRide.id("evento"));
        public static final StreamCodec<ByteBuf, Event> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Event::kind,
                UUIDUtil.STREAM_CODEC, Event::who,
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

    /** Z while the VAR is open. */
    public record Vote() implements CustomPacketPayload {
        public static final Type<Vote> TYPE = new Type<>(ChiRide.id("voto"));
        public static final StreamCodec<ByteBuf, Vote> CODEC = StreamCodec.unit(new Vote());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** "He laughed!" */
    public record Accuse(UUID who) implements CustomPacketPayload {
        public static final Type<Accuse> TYPE = new Type<>(ChiRide.id("accusa"));
        public static final StreamCodec<ByteBuf, Accuse> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Accuse::who, Accuse::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A ghost calls a temptation. */
    public record Haunt(int tempt) implements CustomPacketPayload {
        public static final Type<Haunt> TYPE = new Type<>(ChiRide.id("tentazione"));
        public static final StreamCodec<ByteBuf, Haunt> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Haunt::tempt, Haunt::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** What the voice chat of this client is set to: {@link #MIC_OK}... */
    public record Mic(int how) implements CustomPacketPayload {
        public static final Type<Mic> TYPE = new Type<>(ChiRide.id("microfono"));
        public static final StreamCodec<ByteBuf, Mic> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Mic::how, Mic::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static final int MIC_OK = 0;
    /** Push to talk: a laugh is not heard unless the key is down. */
    public static final int MIC_PUSH = 1;
    public static final int MIC_MUTED = 2;
    /** The voice chat is off, or not installed. */
    public static final int MIC_NONE = 3;

    // ------------------------------------------------------------------

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Meters.TYPE, Meters.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Case.TYPE, Case.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE, Event.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Vote.TYPE, Vote.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Accuse.TYPE, Accuse.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Haunt.TYPE, Haunt.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Mic.TYPE, Mic.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Vote.TYPE, (payload, context) -> Var.vote(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Accuse.TYPE, (payload, context) -> Var.accuse(context.player(), payload.who()));
        ServerPlayNetworking.registerGlobalReceiver(Haunt.TYPE, (payload, context) -> Ghosts.haunt(context.player(), payload.tempt()));
        ServerPlayNetworking.registerGlobalReceiver(Mic.TYPE, (payload, context) -> com.chiride.game.Match.microphone(context.player(), payload.how()));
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
