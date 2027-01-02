package com.ascensore.net;

import com.ascensore.Ascensore;
import com.ascensore.lift.LiftState;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Every packet of the mod: all from the server to the clients (the lever is a normal click). */
public final class Net {
    private Net() {
    }

    /** What the lift is doing. */
    public record Sync(LiftState state) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Ascensore.id("stato"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(LiftState.CODEC, Sync::state, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show or hear now: see {@link Fx}. */
    public record Event(int kind, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(Ascensore.id("evento"));
        public static final StreamCodec<ByteBuf, Event> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Event::kind,
                ByteBufCodecs.INT, Event::a,
                ByteBufCodecs.INT, Event::b,
                ByteBufCodecs.STRING_UTF8, Event::text,
                Event::new);

        public static Event of(int kind) {
            return new Event(kind, 0, 0, "");
        }

        public static Event of(int kind, int a) {
            return new Event(kind, a, 0, "");
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * It is in your face.
     *
     * @param kind  the monster
     * @param skin  whoever it was
     * @param lost  the run is over (false = it only took you)
     * @param floor where it happened
     * @param time  how long this attempt lasted, in ticks
     * @param next  the attempt that starts now
     * @param who   the last one who touched the lever ("" = nobody)
     */
    public record Scare(String kind, String skin, boolean lost, int floor, int time, int next, String who) implements CustomPacketPayload {
        public static final Type<Scare> TYPE = new Type<>(Ascensore.id("spavento"));
        public static final StreamCodec<ByteBuf, Scare> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Scare::kind,
                ByteBufCodecs.STRING_UTF8, Scare::skin,
                ByteBufCodecs.BOOL, Scare::lost,
                ByteBufCodecs.VAR_INT, Scare::floor,
                ByteBufCodecs.VAR_INT, Scare::time,
                ByteBufCodecs.VAR_INT, Scare::next,
                ByteBufCodecs.STRING_UTF8, Scare::who,
                Scare::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The numbers at the end: lines already ready to be shown, each a translation key and its value. */
    public record Result(List<String> keys, List<String> values) implements CustomPacketPayload {
        public static final Type<Result> TYPE = new Type<>(Ascensore.id("fine"));
        public static final StreamCodec<ByteBuf, Result> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Result::keys,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Result::values,
                Result::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A skin of the server's folder. */
    public record SkinPng(String id, boolean slim, byte[] png) implements CustomPacketPayload {
        public static final Type<SkinPng> TYPE = new Type<>(Ascensore.id("skin"));
        public static final StreamCodec<ByteBuf, SkinPng> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, SkinPng::id,
                ByteBufCodecs.BOOL, SkinPng::slim,
                ByteBufCodecs.byteArray(128 * 1024), SkinPng::png,
                SkinPng::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE, Event.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Scare.TYPE, Scare.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Result.TYPE, Result.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkinPng.TYPE, SkinPng.CODEC);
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
