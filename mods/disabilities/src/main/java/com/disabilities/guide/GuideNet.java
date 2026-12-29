package com.disabilities.guide;

import com.disabilities.Disabilities;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The packets of the guide. */
public final class GuideNet {
    private GuideNet() {
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(GuideState.TYPE, GuideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Celebrate.TYPE, Celebrate.CODEC);
    }

    /** A place of the current step: dimension (0 overworld, 1 Nether, 2 End) and position. */
    public record Target(int dim, int x, int y, int z) {
        public static final StreamCodec<ByteBuf, Target> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Target::dim,
                ByteBufCodecs.VAR_INT, Target::x,
                ByteBufCodecs.VAR_INT, Target::y,
                ByteBufCodecs.VAR_INT, Target::z,
                Target::new);
    }

    /** The guide: a bit of {@code done} per finished step, the one to do now, how much of it is done. */
    public record GuideState(int route, int done, int current, int progress, int max, List<Target> targets, boolean on)
            implements CustomPacketPayload {
        public static final Type<GuideState> TYPE = new Type<>(Disabilities.id("guide"));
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

    /** A step of the guide was just finished (or, with the number of steps, the dragon is dead). */
    public record Celebrate(int route, int step) implements CustomPacketPayload {
        public static final Type<Celebrate> TYPE = new Type<>(Disabilities.id("celebrate"));
        public static final StreamCodec<ByteBuf, Celebrate> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Celebrate::route,
                ByteBufCodecs.VAR_INT, Celebrate::step,
                Celebrate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
