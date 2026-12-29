package com.catena.net;

import com.catena.Catena;
import com.catena.chain.Yank;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Every packet of the mod. */
public final class Net {
    private Net() {
    }

    private static final StreamCodec<ByteBuf, List<UUID>> IDS = UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, List<String>> NAMES = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());

    // ------------------------------------------------------------------ server -> client

    /** A piece of chain between two players ({@code colour} = the couple, -1 = everybody's; {@code temporary} = of a mishap). */
    public record Tie(UUID a, UUID b, int colour, boolean temporary) {
        static final StreamCodec<ByteBuf, Tie> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Tie::a,
                UUIDUtil.STREAM_CODEC, Tie::b,
                ByteBufCodecs.INT, Tie::colour,
                ByteBufCodecs.BOOL, Tie::temporary,
                Tie::new);
    }

    /** Every chain that exists now, how long it is and how far it reaches (farther only when it is rubber). */
    public record Chains(List<Tie> ties, float length, float reach, boolean electric) implements CustomPacketPayload {
        public static final Type<Chains> TYPE = new Type<>(Catena.id("catene"));
        public static final StreamCodec<ByteBuf, Chains> CODEC = StreamCodec.composite(
                Tie.CODEC.apply(ByteBufCodecs.list()), Chains::ties,
                ByteBufCodecs.FLOAT, Chains::length,
                ByteBufCodecs.FLOAT, Chains::reach,
                ByteBufCodecs.BOOL, Chains::electric,
                Chains::new);

        public boolean rubber() {
            return this.reach > this.length + 0.01F;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One player of a couple, as everybody sees him. */
    public record Person(UUID id, String name, boolean online, int faults, int yanks, float dragged, float dragging, float dragon) {
        static final StreamCodec<ByteBuf, Person> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Person::id,
                ByteBufCodecs.STRING_UTF8, Person::name,
                ByteBufCodecs.BOOL, Person::online,
                ByteBufCodecs.VAR_INT, Person::faults,
                ByteBufCodecs.VAR_INT, Person::yanks,
                ByteBufCodecs.FLOAT, Person::dragged,
                ByteBufCodecs.FLOAT, Person::dragging,
                ByteBufCodecs.FLOAT, Person::dragon,
                Person::new);
    }

    /** One couple of the race: where it is on the way to the dragon ({@code current} = the step, 11 = won). */
    public record Team(int id, String ship, List<Person> people, int deaths, int current, int progress, int max, boolean winner) {
        static final StreamCodec<ByteBuf, Team> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Team::id,
                ByteBufCodecs.STRING_UTF8, Team::ship,
                Person.CODEC.apply(ByteBufCodecs.list()), Team::people,
                ByteBufCodecs.VAR_INT, Team::deaths,
                ByteBufCodecs.VAR_INT, Team::current,
                ByteBufCodecs.VAR_INT, Team::progress,
                ByteBufCodecs.VAR_INT, Team::max,
                ByteBufCodecs.BOOL, Team::winner,
                Team::new);
    }

    /**
     * The race (every two seconds and when something changes; the client counts the times down in between).
     *
     * @param phase  {@link com.catena.game.MatchData.Phase}
     * @param mishap the mishap in course or -1; {@code spin} ticks before it starts, {@code left} ticks left of {@code total}
     * @param next   ticks to the next one (-1 = there are none)
     */
    public record GameState(int phase, boolean paused, int elapsed, int mishap, int spin, int left, int total, int next, List<Team> teams)
            implements CustomPacketPayload {
        public static final Type<GameState> TYPE = new Type<>(Catena.id("gara"));
        public static final StreamCodec<ByteBuf, GameState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GameState::phase,
                ByteBufCodecs.BOOL, GameState::paused,
                ByteBufCodecs.VAR_INT, GameState::elapsed,
                ByteBufCodecs.INT, GameState::mishap,
                ByteBufCodecs.VAR_INT, GameState::spin,
                ByteBufCodecs.VAR_INT, GameState::left,
                ByteBufCodecs.VAR_INT, GameState::total,
                ByteBufCodecs.INT, GameState::next,
                Team.CODEC.apply(ByteBufCodecs.list()), GameState::teams,
                GameState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show or hear now: see {@link Fx}. */
    public record Event(int kind, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(Catena.id("evento"));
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

    /** One couple of the draw: {@code chosen} = put together by hand (its faces do not spin). */
    public record Row(int id, String ship, List<UUID> ids, List<String> names, boolean chosen) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Row::id,
                ByteBufCodecs.STRING_UTF8, Row::ship,
                IDS, Row::ids,
                NAMES, Row::names,
                ByteBufCodecs.BOOL, Row::chosen,
                Row::new);
    }

    /** The draw of the couples, on everybody's screen, one row every {@code each} ticks. */
    public record Draw(List<Row> rows, int each) implements CustomPacketPayload {
        public static final Type<Draw> TYPE = new Type<>(Catena.id("estrazione"));
        public static final StreamCodec<ByteBuf, Draw> CODEC = StreamCodec.composite(
                Row.CODEC.apply(ByteBufCodecs.list()), Draw::rows,
                ByteBufCodecs.VAR_INT, Draw::each,
                Draw::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** You all died together: who, whose fault, how, and the line to read. */
    public record Death(List<UUID> ids, List<String> names, UUID guilty, String guiltyName, boolean murder, Component cause, String line, int deaths,
                        int faults, int couple, int ticks) implements CustomPacketPayload {
        public static final Type<Death> TYPE = new Type<>(Catena.id("morte"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Death> CODEC = new StreamCodec<>() {
            @Override
            public Death decode(RegistryFriendlyByteBuf b) {
                return new Death(IDS.decode(b), NAMES.decode(b), UUIDUtil.STREAM_CODEC.decode(b), ByteBufCodecs.STRING_UTF8.decode(b), b.readBoolean(),
                        ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b), ByteBufCodecs.STRING_UTF8.decode(b), b.readVarInt(), b.readVarInt(), b.readInt(),
                        b.readVarInt());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf b, Death d) {
                IDS.encode(b, d.ids);
                NAMES.encode(b, d.names);
                UUIDUtil.STREAM_CODEC.encode(b, d.guilty);
                ByteBufCodecs.STRING_UTF8.encode(b, d.guiltyName);
                b.writeBoolean(d.murder);
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, d.cause);
                ByteBufCodecs.STRING_UTF8.encode(b, d.line);
                b.writeVarInt(d.deaths);
                b.writeVarInt(d.faults);
                b.writeInt(d.couple);
                b.writeVarInt(d.ticks);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ---- the guide (one per couple)

    /** A place the guide points at: dimension (0 overworld, 1 Nether, 2 End) and block. */
    public record Target(int dim, int x, int y, int z) {
        static final StreamCodec<ByteBuf, Target> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Target::dim,
                ByteBufCodecs.INT, Target::x,
                ByteBufCodecs.INT, Target::y,
                ByteBufCodecs.INT, Target::z,
                Target::new);
    }

    /** Your couple's guide: the steps done (bits), the one to do, its bar, where to go. */
    public record GuideState(int route, int done, int current, int progress, int max, List<Target> targets, boolean on) implements CustomPacketPayload {
        public static final Type<GuideState> TYPE = new Type<>(Catena.id("guida"));
        public static final StreamCodec<ByteBuf, GuideState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GuideState::route,
                ByteBufCodecs.VAR_INT, GuideState::done,
                ByteBufCodecs.VAR_INT, GuideState::current,
                ByteBufCodecs.VAR_INT, GuideState::progress,
                ByteBufCodecs.VAR_INT, GuideState::max,
                Target.CODEC.apply(ByteBufCodecs.list()), GuideState::targets,
                ByteBufCodecs.BOOL, GuideState::on,
                GuideState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Your couple finished a step. */
    public record Celebrate(int route, int step) implements CustomPacketPayload {
        public static final Type<Celebrate> TYPE = new Type<>(Catena.id("festa"));
        public static final StreamCodec<ByteBuf, Celebrate> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Celebrate::route,
                ByteBufCodecs.VAR_INT, Celebrate::step,
                Celebrate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ client -> server

    /** The key of the yank. */
    public record Pull() implements CustomPacketPayload {
        public static final Pull INSTANCE = new Pull();
        public static final Type<Pull> TYPE = new Type<>(Catena.id("strattone"));
        public static final StreamCodec<ByteBuf, Pull> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Chains.TYPE, Chains.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GameState.TYPE, GameState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE, Event.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Draw.TYPE, Draw.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Death.TYPE, Death.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GuideState.TYPE, GuideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Celebrate.TYPE, Celebrate.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Pull.TYPE, Pull.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Pull.TYPE, (payload, context) -> Yank.yank(context.player()));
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
