package com.letale.net;

import com.letale.Letale;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Every packet of the mod (all from the server to the clients). */
public final class Net {
    private Net() {
    }

    /**
     * The state of the attempts: {@code phase} = {@link com.letale.run.Run.Phase}, the attempt's clock
     * started at game time {@code runStart}, the record, the deaths, the zone; and the rules of the
     * hearts (for the locked hearts on the screen).
     */
    public record RunState(int phase, int attempt, long runStart, long best, int deaths, long wonTicks, int zone, int baseHearts,
            int levelsPerHeart, int levelHearts, int craftedMax) implements CustomPacketPayload {
        public static final Type<RunState> TYPE = new Type<>(Letale.id("run_state"));
        public static final StreamCodec<ByteBuf, RunState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RunState::phase,
                ByteBufCodecs.VAR_INT, RunState::attempt,
                ByteBufCodecs.VAR_LONG, RunState::runStart,
                ByteBufCodecs.VAR_LONG, RunState::best,
                ByteBufCodecs.VAR_INT, RunState::deaths,
                ByteBufCodecs.VAR_LONG, RunState::wonTicks,
                ByteBufCodecs.VAR_INT, RunState::zone,
                ByteBufCodecs.VAR_INT, RunState::baseHearts,
                ByteBufCodecs.VAR_INT, RunState::levelsPerHeart,
                ByteBufCodecs.VAR_INT, RunState::levelHearts,
                ByteBufCodecs.VAR_INT, RunState::craftedMax,
                RunState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Somebody died: the cinematic. {@code extra} = another death during the same cinematic (the name is
     * added to the title).
     */
    public record Death(int victim, String name, Component cause, int attempt, long survived, long best, int deaths, boolean extra)
            implements CustomPacketPayload {
        public static final Type<Death> TYPE = new Type<>(Letale.id("death"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Death> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Death::victim,
                ByteBufCodecs.STRING_UTF8, Death::name,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Death::cause,
                ByteBufCodecs.VAR_INT, Death::attempt,
                ByteBufCodecs.VAR_LONG, Death::survived,
                ByteBufCodecs.VAR_LONG, Death::best,
                ByteBufCodecs.VAR_INT, Death::deaths,
                ByteBufCodecs.BOOL, Death::extra,
                Death::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** To one player: the eyes open on attempt {@code attempt} ({@code alone} = only this player starts again, e.g. back from being offline). */
    public record Wake(int attempt, boolean alone) implements CustomPacketPayload {
        public static final Type<Wake> TYPE = new Type<>(Letale.id("wake"));
        public static final StreamCodec<ByteBuf, Wake> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Wake::attempt,
                ByteBufCodecs.BOOL, Wake::alone,
                Wake::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** To one player: a new heart ({@code hearts} = the total now; {@code crafted} = it was eaten, else a level). */
    public record HeartUnlock(int hearts, boolean crafted) implements CustomPacketPayload {
        public static final Type<HeartUnlock> TYPE = new Type<>(Letale.id("heart_unlock"));
        public static final StreamCodec<ByteBuf, HeartUnlock> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, HeartUnlock::hearts,
                ByteBufCodecs.BOOL, HeartUnlock::crafted,
                HeartUnlock::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * An effect to show (see {@link com.letale.util.Fx}): {@code kind}, an entity and another one (-1 =
     * none), a point, a second point, a value.
     */
    public record Fx(int kind, int entity, int other, float x, float y, float z, float x2, float y2, float z2, float value)
            implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(Letale.id("fx"));
        public static final StreamCodec<ByteBuf, Fx> CODEC = new StreamCodec<>() {
            @Override
            public Fx decode(ByteBuf buf) {
                return new Fx(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
            }

            @Override
            public void encode(ByteBuf buf, Fx fx) {
                ByteBufCodecs.VAR_INT.encode(buf, fx.kind());
                ByteBufCodecs.VAR_INT.encode(buf, fx.entity());
                ByteBufCodecs.VAR_INT.encode(buf, fx.other());
                buf.writeFloat(fx.x());
                buf.writeFloat(fx.y());
                buf.writeFloat(fx.z());
                buf.writeFloat(fx.x2());
                buf.writeFloat(fx.y2());
                buf.writeFloat(fx.z2());
                buf.writeFloat(fx.value());
            }
        };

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
     * The state of the guide (as in Quattro Limiti): {@code done} has a bit per finished step,
     * {@code current} is the step to do, {@code progress} out of {@code max} for the steps that count things.
     */
    public record GuideState(int route, int done, int current, int progress, int max, List<Target> targets, boolean on)
            implements CustomPacketPayload {
        public static final Type<GuideState> TYPE = new Type<>(Letale.id("guide"));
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
        public static final Type<Celebrate> TYPE = new Type<>(Letale.id("celebrate"));
        public static final StreamCodec<ByteBuf, Celebrate> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Celebrate::route,
                ByteBufCodecs.VAR_INT, Celebrate::step,
                Celebrate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The night of the blood moon lasts until game time {@code until} (0 = no blood moon). */
    public record BloodMoon(long until) implements CustomPacketPayload {
        public static final Type<BloodMoon> TYPE = new Type<>(Letale.id("blood_moon"));
        public static final StreamCodec<ByteBuf, BloodMoon> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, BloodMoon::until,
                BloodMoon::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(BloodMoon.TYPE, BloodMoon.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RunState.TYPE, RunState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Death.TYPE, Death.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Wake.TYPE, Wake.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HeartUnlock.TYPE, HeartUnlock.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GuideState.TYPE, GuideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Celebrate.TYPE, Celebrate.CODEC);
    }

    /** Sends to a player only if their client has the mod. */
    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
