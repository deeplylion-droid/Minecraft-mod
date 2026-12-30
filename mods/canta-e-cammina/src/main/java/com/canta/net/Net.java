package com.canta.net;

import com.canta.Canta;
import com.canta.voice.Microphone;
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

/** Every packet of the mod (the guide has its own: {@link com.canta.guide.GuideNet}). */
public final class Net {
    private Net() {
    }

    // ------------------------------------------------------------------ server -> client

    /** One player who has to stand still in the red, and what it has cost him. */
    public record Person(UUID id, String name, boolean online, float hearts, int fines, int deaths) {
        static final StreamCodec<ByteBuf, Person> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Person::id,
                ByteBufCodecs.STRING_UTF8, Person::name,
                ByteBufCodecs.BOOL, Person::online,
                ByteBufCodecs.FLOAT, Person::hearts,
                ByteBufCodecs.VAR_INT, Person::fines,
                ByteBufCodecs.VAR_INT, Person::deaths,
                Person::new);
    }

    /** The singer: who she is, what the bar calls her, how long she has sung in all, her longest song, how many times she stopped (ticks). */
    public record Singer(UUID id, String name, int sung, int longest, int stops) {
        static final StreamCodec<ByteBuf, Singer> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Singer::id,
                ByteBufCodecs.STRING_UTF8, Singer::name,
                ByteBufCodecs.VAR_INT, Singer::sung,
                ByteBufCodecs.VAR_INT, Singer::longest,
                ByteBufCodecs.VAR_INT, Singer::stops,
                Singer::new);
    }

    /**
     * The show: at every change of the light, and every two seconds (the client counts on in between).
     *
     * @param phase {@link com.canta.game.ShowData.Phase}
     * @param flags {@link #PAUSED}, {@link #WAITING}...
     * @param since ticks since the light changed
     */
    public record State(int phase, int flags, int elapsed, int since, Singer singer, List<Person> people) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(Canta.id("stato"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::phase,
                ByteBufCodecs.VAR_INT, State::flags,
                ByteBufCodecs.VAR_INT, State::elapsed,
                ByteBufCodecs.VAR_INT, State::since,
                Singer.CODEC, State::singer,
                Person.CODEC.apply(ByteBufCodecs.list()), State::people,
                State::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static final int PAUSED = 1;
    /** The singer is not on the server: nobody is punished until she is back. */
    public static final int WAITING = 2;
    public static final int GREEN = 4;
    /** In the red nobody can move at all (instead of losing a heart). */
    public static final int BLOCK = 8;
    public static final int SINGER_FREE = 16;

    /** Only to the singer, while she is listened to: how loud she is, how loud she must be, and what the mod hears ({@link Microphone}). */
    public record Meter(int level, int threshold, int hears) implements CustomPacketPayload {
        public static final Type<Meter> TYPE = new Type<>(Canta.id("volume"));
        public static final StreamCodec<ByteBuf, Meter> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Meter::level,
                ByteBufCodecs.VAR_INT, Meter::threshold,
                ByteBufCodecs.VAR_INT, Meter::hears,
                Meter::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show or hear now: see {@link Fx}. */
    public record Event(int kind, UUID who, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(Canta.id("evento"));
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

    /** The key that stands in for the microphone, pressed or let go. */
    public record Key(boolean down) implements CustomPacketPayload {
        public static final Type<Key> TYPE = new Type<>(Canta.id("tasto"));
        public static final StreamCodec<ByteBuf, Key> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Key::down, Key::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Meter.TYPE, Meter.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE, Event.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Key.TYPE, Key.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Key.TYPE, (payload, context) -> Microphone.key(context.player().getUUID(), payload.down()));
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
