package com.troll.net;

import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import java.util.List;
import com.troll.Troll;
import com.troll.config.TrollConfig;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Optional;
import java.util.UUID;

/** Packets between the clients and the server. */
public final class Net {
    private Net() {
    }

    /** The king picked a power on the wheel (and the player he was looking at). */
    public record Cast(int power, Optional<UUID> target) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(Troll.id("cast"));
        public static final StreamCodec<ByteBuf, Cast> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cast::power, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Cast::target, Cast::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The king shows or hides his glitch form (the centre of the wheel). */
    public record Form() implements CustomPacketPayload {
        public static final Form INSTANCE = new Form();
        public static final Type<Form> TYPE = new Type<>(Troll.id("form"));
        public static final StreamCodec<ByteBuf, Form> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The character file, to every client. */
    public record Config(TrollConfig config) implements CustomPacketPayload {
        public static final Type<Config> TYPE = new Type<>(Troll.id("config"));
        public static final StreamCodec<ByteBuf, Config> CODEC = TrollConfig.STREAM_CODEC.map(Config::new, Config::config);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Something to see and hear: a power hitting someone, a swap point, the lag jumping back, the ghost
     * popping out, the antivirus blocking... {@code entity} is who it happens to (or -1), the position
     * where, {@code data} a small extra (the power, a count...).
     */
    public record Fx(int kind, int entity, double x, double y, double z, int data) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(Troll.id("fx"));
        public static final StreamCodec<ByteBuf, Fx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fx::kind, ByteBufCodecs.VAR_INT, Fx::entity,
                ByteBufCodecs.DOUBLE, Fx::x, ByteBufCodecs.DOUBLE, Fx::y, ByteBufCodecs.DOUBLE, Fx::z,
                ByteBufCodecs.VAR_INT, Fx::data, Fx::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The creature uses one of its powers (0-3). */
    public record CreatureCast(int power) implements CustomPacketPayload {
        public static final Type<CreatureCast> TYPE = new Type<>(Troll.id("creature_cast"));
        public static final StreamCodec<ByteBuf, CreatureCast> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CreatureCast::power, CreatureCast::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The creature's file, as text (stages, look, powers: the client needs it to draw and to swim). */
    public record CreatureConfig(String text) implements CustomPacketPayload {
        public static final Type<CreatureConfig> TYPE = new Type<>(Troll.id("creature_config"));
        public static final StreamCodec<ByteBuf, CreatureConfig> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(200000), CreatureConfig::text, CreatureConfig::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** To the creature: what it just ate and how much it is worth. */
    public record Ate(float points, Component what) implements CustomPacketPayload {
        public static final Type<Ate> TYPE = new Type<>(Troll.id("ate"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ate> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Ate::points, ComponentSerialization.STREAM_CODEC, Ate::what, Ate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A wave starts from here and runs out to {@code radius}. */
    public record Wave(int by, double x, double y, double z, float radius) implements CustomPacketPayload {
        public static final Type<Wave> TYPE = new Type<>(Troll.id("wave"));
        public static final StreamCodec<ByteBuf, Wave> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Wave::by, ByteBufCodecs.DOUBLE, Wave::x, ByteBufCodecs.DOUBLE, Wave::y, ByteBufCodecs.DOUBLE, Wave::z,
                ByteBufCodecs.FLOAT, Wave::radius, Wave::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The one-chunk arena in the dimension where the player is: its corner, its colour, may arrows leave it, is it flooded and up to where. */
    public record Arena(boolean on, int minX, int minZ, int colour, boolean arrows, boolean water, int top) implements CustomPacketPayload {
        public static final Type<Arena> TYPE = new Type<>(Troll.id("arena"));
        public static final StreamCodec<ByteBuf, Arena> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Arena::on, ByteBufCodecs.VAR_INT, Arena::minX, ByteBufCodecs.VAR_INT, Arena::minZ, ByteBufCodecs.INT, Arena::colour,
                ByteBufCodecs.BOOL, Arena::arrows, ByteBufCodecs.BOOL, Arena::water, ByteBufCodecs.VAR_INT, Arena::top, Arena::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Somewhere the guide points at: dimension (0 overworld, 1 Nether, 2 End) and block. */
    public record Target(int dim, int x, int y, int z) {
        public static final StreamCodec<ByteBuf, Target> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Target::dim, ByteBufCodecs.VAR_INT, Target::x, ByteBufCodecs.VAR_INT, Target::y, ByteBufCodecs.VAR_INT, Target::z, Target::new);
    }

    /** The guide to the dragon: finished steps, the current one, how much of it is done, where to go. */
    public record GuideState(int route, int done, int current, int progress, int max, List<Target> targets, boolean on) implements CustomPacketPayload {
        public static final Type<GuideState> TYPE = new Type<>(Troll.id("guide"));
        public static final StreamCodec<ByteBuf, GuideState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GuideState::route, ByteBufCodecs.VAR_INT, GuideState::done, ByteBufCodecs.VAR_INT, GuideState::current,
                ByteBufCodecs.VAR_INT, GuideState::progress, ByteBufCodecs.VAR_INT, GuideState::max,
                Target.CODEC.apply(ByteBufCodecs.list()), GuideState::targets, ByteBufCodecs.BOOL, GuideState::on, GuideState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A step of the guide is done: the big icon and the confetti. */
    public record Celebrate(int route, int step) implements CustomPacketPayload {
        public static final Type<Celebrate> TYPE = new Type<>(Troll.id("celebrate"));
        public static final StreamCodec<ByteBuf, Celebrate> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Celebrate::route, ByteBufCodecs.VAR_INT, Celebrate::step, Celebrate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Kinds of {@link Fx}. */
    public static final int HIT = 0;
    public static final int SWAP = 1;
    public static final int LAG_JUMP = 2;
    public static final int POP = 3;
    public static final int BLOCKED = 4;
    public static final int DECOY_SPAWN = 5;
    public static final int DECOY_VANISH = 6;
    public static final int INVIS_ON = 7;
    public static final int INVIS_OFF = 8;
    public static final int FORM_ON = 9;
    public static final int FORM_OFF = 10;
    public static final int CLEANED = 11;
    public static final int IMMUNE = 12;
    public static final int CROWNED = 13;
    public static final int SHUFFLED = 14;
    public static final int CLEAN_HIT = 15;
    // the creature
    public static final int CREATURE_BORN = 20;
    public static final int EVOLVED = 21;
    public static final int GULP = 22;
    public static final int DASHED = 23;
    public static final int CRUNCHED = 24;
    public static final int SWEPT = 25;
    public static final int CALLED = 26;
    public static final int BITTEN = 27;

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(Cast.TYPE, Cast.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Form.TYPE, Form.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CreatureCast.TYPE, CreatureCast.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Config.TYPE, Config.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CreatureConfig.TYPE, CreatureConfig.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Ate.TYPE, Ate.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Wave.TYPE, Wave.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Arena.TYPE, Arena.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GuideState.TYPE, GuideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Celebrate.TYPE, Celebrate.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
    }
}
