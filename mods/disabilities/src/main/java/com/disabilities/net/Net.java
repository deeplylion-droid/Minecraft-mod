package com.disabilities.net;

import com.disabilities.Disabilities;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Every packet of the mod. */
public final class Net {
    private Net() {
    }

    /**
     * Server to client: pick your conditions now, from {@code min} to {@code max} of them
     * ({@code taken} = conditions other players already have).
     */
    public record OpenChooser(long taken, int min, int max) implements CustomPacketPayload {
        public static final Type<OpenChooser> TYPE = new Type<>(Disabilities.id("open_chooser"));
        public static final StreamCodec<ByteBuf, OpenChooser> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, OpenChooser::taken,
                ByteBufCodecs.VAR_INT, OpenChooser::min,
                ByteBufCodecs.VAR_INT, OpenChooser::max,
                OpenChooser::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the conditions picked in the chooser. */
    public record Choose(long mask) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(Disabilities.id("choose"));
        public static final StreamCodec<ByteBuf, Choose> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Choose::mask, Choose::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: a mute player makes a gesture. */
    public record MakeGesture(int gesture) implements CustomPacketPayload {
        public static final Type<MakeGesture> TYPE = new Type<>(Disabilities.id("make_gesture"));
        public static final StreamCodec<ByteBuf, MakeGesture> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MakeGesture::gesture, MakeGesture::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to clients: player {@code entityId} is making a gesture (arm animation and bubble). */
    public record ShowGesture(int entityId, int gesture) implements CustomPacketPayload {
        public static final Type<ShowGesture> TYPE = new Type<>(Disabilities.id("show_gesture"));
        public static final StreamCodec<ByteBuf, ShowGesture> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ShowGesture::entityId,
                ByteBufCodecs.VAR_INT, ShowGesture::gesture,
                ShowGesture::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to clients: a speech bubble over a player's head (tics, confusion). */
    public record Bubble(int entityId, Component text, int ticks) implements CustomPacketPayload {
        public static final Type<Bubble> TYPE = new Type<>(Disabilities.id("bubble"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Bubble> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Bubble::entityId,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Bubble::text,
                ByteBufCodecs.VAR_INT, Bubble::ticks,
                Bubble::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to the player concerned: something happens to your body (sneeze, tic, stumble...). */
    public record Episode(int kind, int arg) implements CustomPacketPayload {
        public static final Type<Episode> TYPE = new Type<>(Disabilities.id("episode"));
        public static final StreamCodec<ByteBuf, Episode> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Episode::kind,
                ByteBufCodecs.VAR_INT, Episode::arg,
                Episode::new);

        public Episode(EpisodeKind kind, int arg) {
            this(kind.ordinal(), arg);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to clients: everybody's conditions (for the tab list, also for players far away). */
    public record Roster(java.util.Map<java.util.UUID, Long> masks) implements CustomPacketPayload {
        public static final Type<Roster> TYPE = new Type<>(Disabilities.id("roster"));
        public static final StreamCodec<ByteBuf, Roster> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(java.util.HashMap::new, net.minecraft.core.UUIDUtil.STREAM_CODEC, ByteBufCodecs.VAR_LONG), Roster::masks,
                Roster::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: a giant hit their head on the ceiling while jumping. */
    public record Bonk() implements CustomPacketPayload {
        public static final Bonk INSTANCE = new Bonk();
        public static final Type<Bonk> TYPE = new Type<>(Disabilities.id("bonk"));
        public static final StreamCodec<ByteBuf, Bonk> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: too much noise for someone with hyperacusis (only their client hears it). */
    public record Noise() implements CustomPacketPayload {
        public static final Noise INSTANCE = new Noise();
        public static final Type<Noise> TYPE = new Type<>(Disabilities.id("noise"));
        public static final StreamCodec<ByteBuf, Noise> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server (motion sickness): how sick the motion makes you, 0-100, measured by your own client. */
    public record Queasy(int level) implements CustomPacketPayload {
        public static final Type<Queasy> TYPE = new Type<>(Disabilities.id("queasy"));
        public static final StreamCodec<ByteBuf, Queasy> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Queasy::level, Queasy::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server (motion sickness): too much, you throw up. */
    public record Vomit() implements CustomPacketPayload {
        public static final Vomit INSTANCE = new Vomit();
        public static final Type<Vomit> TYPE = new Type<>(Disabilities.id("vomit"));
        public static final StreamCodec<ByteBuf, Vomit> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to clients: the countdown to the next new conditions, sent every second and whenever it
     * stops or starts again. {@code mode}: one of the {@code Reroll.MODE_*} values.
     */
    public record Countdown(int left, int period, int mode, int round) implements CustomPacketPayload {
        public static final Type<Countdown> TYPE = new Type<>(Disabilities.id("countdown"));
        public static final StreamCodec<ByteBuf, Countdown> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Countdown::left,
                ByteBufCodecs.VAR_INT, Countdown::period,
                ByteBufCodecs.VAR_INT, Countdown::mode,
                ByteBufCodecs.VAR_INT, Countdown::round,
                Countdown::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to the player concerned: new conditions were dealt to you ({@code round} 0 = the first
     * ones, when you join). {@code from} has, for each new condition in the order of
     * {@code Picks.list(after)}, the name of the player who had it before ("" = nobody).
     */
    public record Dealt(int round, long before, long after, java.util.List<String> from) implements CustomPacketPayload {
        public static final Type<Dealt> TYPE = new Type<>(Disabilities.id("dealt"));
        public static final StreamCodec<ByteBuf, Dealt> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Dealt::round,
                ByteBufCodecs.VAR_LONG, Dealt::before,
                ByteBufCodecs.VAR_LONG, Dealt::after,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Dealt::from,
                Dealt::new);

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
        PayloadTypeRegistry.clientboundPlay().register(Bubble.TYPE, Bubble.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Episode.TYPE, Episode.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Roster.TYPE, Roster.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Bonk.TYPE, Bonk.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Noise.TYPE, Noise.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Queasy.TYPE, Queasy.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Vomit.TYPE, Vomit.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Countdown.TYPE, Countdown.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Dealt.TYPE, Dealt.CODEC);
    }
}
