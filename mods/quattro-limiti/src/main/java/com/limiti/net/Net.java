package com.limiti.net;

import com.limiti.Limiti;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Every packet of the mod. */
public final class Net {
    private Net() {
    }

    /**
     * Server to client: pick your limit now. {@code blocked} = limits you cannot pick (someone else has
     * them while others are still free); {@code holders} = for each limit, who already has it.
     */
    public record OpenChooser(int blocked, List<String> holders) implements CustomPacketPayload {
        public static final Type<OpenChooser> TYPE = new Type<>(Limiti.id("open_chooser"));
        public static final StreamCodec<ByteBuf, OpenChooser> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenChooser::blocked,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OpenChooser::holders,
                OpenChooser::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the limit picked in the chooser. */
    public record Choose(int limit) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(Limiti.id("choose"));
        public static final StreamCodec<ByteBuf, Choose> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choose::limit, Choose::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: make a gesture. */
    public record MakeGesture(int gesture) implements CustomPacketPayload {
        public static final Type<MakeGesture> TYPE = new Type<>(Limiti.id("make_gesture"));
        public static final StreamCodec<ByteBuf, MakeGesture> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MakeGesture::gesture, MakeGesture::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to clients: player {@code entityId} makes a gesture (animation and bubble). */
    public record ShowGesture(int entityId, int gesture) implements CustomPacketPayload {
        public static final Type<ShowGesture> TYPE = new Type<>(Limiti.id("show_gesture"));
        public static final StreamCodec<ByteBuf, ShowGesture> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ShowGesture::entityId,
                ByteBufCodecs.VAR_INT, ShowGesture::gesture,
                ShowGesture::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to clients: player {@code entityId} points at {@code pos}, or at entity {@code target}
     * (-1 = a block): a coloured beam there for a while.
     */
    public record Ping(int entityId, int target, BlockPos pos, int color) implements CustomPacketPayload {
        public static final Type<Ping> TYPE = new Type<>(Limiti.id("ping"));
        public static final StreamCodec<ByteBuf, Ping> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ping::entityId,
                ByteBufCodecs.VAR_INT, Ping::target,
                BlockPos.STREAM_CODEC, Ping::pos,
                ByteBufCodecs.INT, Ping::color,
                Ping::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Where the current step wants you to go, in one dimension (0 overworld, 1 nether, 2 end). */
    public record Target(int dim, int x, int y, int z) {
        public static final StreamCodec<ByteBuf, Target> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Target::dim,
                ByteBufCodecs.VAR_INT, Target::x,
                ByteBufCodecs.VAR_INT, Target::y,
                ByteBufCodecs.VAR_INT, Target::z,
                Target::new);
    }

    /**
     * Server to clients: the state of the guide. {@code route} is the {@link com.limiti.guide.Route} of
     * this world (dragon or Warden), {@code done} has a bit per finished step (bit = position in the
     * route), {@code current} is the position of the step to do (or the number of steps when all are
     * done), {@code progress} out of {@code max} for the steps that count things.
     */
    public record GuideState(int route, int done, int current, int progress, int max, List<Target> targets, boolean on)
            implements CustomPacketPayload {
        public static final Type<GuideState> TYPE = new Type<>(Limiti.id("guide"));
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

    /**
     * Server to clients: the step at position {@code step} of the route was just finished (or, with the
     * number of steps of the route, the last enemy is dead).
     */
    public record Celebrate(int route, int step) implements CustomPacketPayload {
        public static final Type<Celebrate> TYPE = new Type<>(Limiti.id("celebrate"));
        public static final StreamCodec<ByteBuf, Celebrate> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Celebrate::route,
                ByteBufCodecs.VAR_INT, Celebrate::step,
                Celebrate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to clients: everybody's limit (ordinal), for the tab list, also for players far away. */
    public record Roster(Map<UUID, Integer> limits) implements CustomPacketPayload {
        public static final Type<Roster> TYPE = new Type<>(Limiti.id("roster"));
        public static final StreamCodec<ByteBuf, Roster> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, UUIDUtil.STREAM_CODEC, ByteBufCodecs.VAR_INT), Roster::limits,
                Roster::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(OpenChooser.TYPE, OpenChooser.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Choose.TYPE, Choose.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(MakeGesture.TYPE, MakeGesture.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShowGesture.TYPE, ShowGesture.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Ping.TYPE, Ping.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GuideState.TYPE, GuideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Celebrate.TYPE, Celebrate.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Roster.TYPE, Roster.CODEC);
    }
}
