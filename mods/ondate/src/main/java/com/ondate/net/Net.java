package com.ondate.net;

import com.ondate.Ondate;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Every packet of the mod. */
public final class Net {
    private Net() {
    }

    // ------------------------------------------------------------------ server -> client

    /**
     * The game as every screen shows it (sent every second and when something changes; the client counts the
     * seconds down by itself in between).
     *
     * @param phase    {@link com.ondate.game.Phase} ordinal
     * @param wave     1-based number of the current (or coming) wave; {@code waves + 1} for the boss
     * @param remaining ticks left of the countdown
     * @param total    ticks of the whole countdown
     * @param left     creatures of the wave still alive or to come
     * @param waveTotal creatures of the wave in all
     * @param sides    the sides the wave comes from ({@link com.ondate.scenario.Side#bit()})
     * @param alarm    0 none, 1 normal, 2 maximum alert
     * @param centre   the centre of the bunker
     * @param you      {@link #DIRECTOR}, {@link #OUT}, {@link #MEMBER}, {@link #HERE} (in the bunker's dimension)
     */
    public record GameState(int phase, boolean paused, int wave, int waves, String waveName, String scenario, int remaining, int total,
                            int left, int waveTotal, int alive, int members, int sides, int alarm, long centre, String boss, String director,
                            int you, String next) implements CustomPacketPayload {
        public static final Type<GameState> TYPE = new Type<>(Ondate.id("stato"));
        public static final StreamCodec<ByteBuf, GameState> CODEC = new StreamCodec<>() {
            @Override
            public GameState decode(ByteBuf b) {
                return new GameState(VI(b), b.readBoolean(), VI(b), VI(b), S(b), S(b), VI(b), VI(b), VI(b), VI(b), VI(b), VI(b), VI(b), VI(b),
                        b.readLong(), S(b), S(b), VI(b), S(b));
            }

            @Override
            public void encode(ByteBuf b, GameState s) {
                VI(b, s.phase);
                b.writeBoolean(s.paused);
                VI(b, s.wave);
                VI(b, s.waves);
                S(b, s.waveName);
                S(b, s.scenario);
                VI(b, s.remaining);
                VI(b, s.total);
                VI(b, s.left);
                VI(b, s.waveTotal);
                VI(b, s.alive);
                VI(b, s.members);
                VI(b, s.sides);
                VI(b, s.alarm);
                b.writeLong(s.centre);
                S(b, s.boss);
                S(b, s.director);
                VI(b, s.you);
                S(b, s.next);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static final int DIRECTOR = 1;
    public static final int OUT = 2;
    public static final int MEMBER = 4;
    public static final int HERE = 8;
    /** The game waits: the players still in it are all offline (not the director's pause). */
    public static final int WAITING = 16;

    /**
     * Something to show or hear now (see {@link Fx}): {@code kind}, a number, a strength, a text.
     */
    public record Event(int kind, int number, float strength, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(Ondate.id("evento"));
        public static final StreamCodec<ByteBuf, Event> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Event::kind,
                ByteBufCodecs.VAR_INT, Event::number,
                ByteBufCodecs.FLOAT, Event::strength,
                ByteBufCodecs.STRING_UTF8, Event::text,
                Event::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * The remote's screen: the scenarios ({@code ids} and {@code names}), the one chosen, the minutes, the
     * director, and the problems of the files.
     */
    public record Remote(boolean open, List<String> ids, List<String> names, List<Integer> waves, int chosen, int minutes, String director,
                         List<String> problems, String message, boolean error) implements CustomPacketPayload {
        public static final Type<Remote> TYPE = new Type<>(Ondate.id("telecomando"));
        public static final StreamCodec<ByteBuf, Remote> CODEC = new StreamCodec<>() {
            @Override
            public Remote decode(ByteBuf b) {
                return new Remote(b.readBoolean(), LIST.decode(b), LIST.decode(b), INTS.decode(b), VI(b), VI(b), S(b), LIST.decode(b), S(b),
                        b.readBoolean());
            }

            @Override
            public void encode(ByteBuf b, Remote r) {
                b.writeBoolean(r.open);
                LIST.encode(b, r.ids);
                LIST.encode(b, r.names);
                INTS.encode(b, r.waves);
                VI(b, r.chosen);
                VI(b, r.minutes);
                S(b, r.director);
                LIST.encode(b, r.problems);
                S(b, r.message);
                b.writeBoolean(r.error);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ client -> server

    /** A button of the remote ({@link com.ondate.server.Remote}), with a number (the minutes, the scenario...). */
    public record Press(int action, int number) implements CustomPacketPayload {
        public static final Type<Press> TYPE = new Type<>(Ondate.id("tasto"));
        public static final StreamCodec<ByteBuf, Press> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Press::action,
                ByteBufCodecs.VAR_INT, Press::number,
                Press::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final StreamCodec<ByteBuf, List<String>> LIST = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, List<Integer>> INTS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list());

    private static int VI(ByteBuf b) {
        return ByteBufCodecs.VAR_INT.decode(b);
    }

    private static void VI(ByteBuf b, int v) {
        ByteBufCodecs.VAR_INT.encode(b, v);
    }

    private static String S(ByteBuf b) {
        return ByteBufCodecs.STRING_UTF8.decode(b);
    }

    private static void S(ByteBuf b, String s) {
        ByteBufCodecs.STRING_UTF8.encode(b, s);
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(GameState.TYPE, GameState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE, Event.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Remote.TYPE, Remote.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Press.TYPE, Press.CODEC);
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
