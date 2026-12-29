package com.disabilities.net;

import com.disabilities.Disabilities;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

/** The packets of the "every disability at once" challenge (1.3.0). */
public final class AllNet {
    private AllNet() {
    }

    /** What a {@link Scene} is about. */
    public static final int START = 0;
    /** a = what goes to rest, b = what comes to work. */
    public static final int TURN = 1;
    /** {@code name} has got rid of condition {@code n}; a = how many are left. */
    public static final int REMOVED = 2;
    /** {@code name} has nothing left. */
    public static final int HEALED = 3;
    public static final int STOP = 4;

    /** The clock, every second and when something changes. */
    public record State(boolean on, boolean paused, int left, int period, int turn, long time) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(Disabilities.id("all_state"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, State::on,
                ByteBufCodecs.BOOL, State::paused,
                ByteBufCodecs.VAR_INT, State::left,
                ByteBufCodecs.VAR_INT, State::period,
                ByteBufCodecs.VAR_INT, State::turn,
                ByteBufCodecs.VAR_LONG, State::time,
                State::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show on this player's screen. */
    public record Scene(int kind, long a, long b, UUID who, String name, int n) implements CustomPacketPayload {
        public static final Type<Scene> TYPE = new Type<>(Disabilities.id("all_scene"));
        public static final StreamCodec<ByteBuf, Scene> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Scene::kind,
                ByteBufCodecs.VAR_LONG, Scene::a,
                ByteBufCodecs.VAR_LONG, Scene::b,
                UUIDUtil.STREAM_CODEC, Scene::who,
                ByteBufCodecs.STRING_UTF8, Scene::name,
                ByteBufCodecs.VAR_INT, Scene::n,
                Scene::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** You died: choose what to get rid of. */
    public record OpenRemoval(int owed) implements CustomPacketPayload {
        public static final Type<OpenRemoval> TYPE = new Type<>(Disabilities.id("all_removal"));
        public static final StreamCodec<ByteBuf, OpenRemoval> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenRemoval::owed, OpenRemoval::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The answer: the condition's ordinal. */
    public record Remove(int condition) implements CustomPacketPayload {
        public static final Type<Remove> TYPE = new Type<>(Disabilities.id("all_remove"));
        public static final StreamCodec<ByteBuf, Remove> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Remove::condition, Remove::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One player at the end. */
    public record Row(UUID id, String name, int left, int deaths) {
        public static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Row::id,
                ByteBufCodecs.STRING_UTF8, Row::name,
                ByteBufCodecs.VAR_INT, Row::left,
                ByteBufCodecs.VAR_INT, Row::deaths,
                Row::new);
    }

    /** The dragon is dead: how long it took and in what shape everybody got there. */
    public record End(long time, List<Row> rows) implements CustomPacketPayload {
        public static final Type<End> TYPE = new Type<>(Disabilities.id("all_end"));
        public static final StreamCodec<ByteBuf, End> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, End::time,
                Row.CODEC.apply(ByteBufCodecs.list()), End::rows,
                End::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Scene.TYPE, Scene.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenRemoval.TYPE, OpenRemoval.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(End.TYPE, End.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Remove.TYPE, Remove.CODEC);
    }
}
