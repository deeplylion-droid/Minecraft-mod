package com.tsunami.net;

import com.tsunami.Tsunami;
import com.tsunami.game.WaveState;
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

    /** The tsunami (and the bunker) as every client draws it. */
    public record WaveSync(WaveState state) implements CustomPacketPayload {
        public static final Type<WaveSync> TYPE = new Type<>(Tsunami.id("wave"));
        public static final StreamCodec<ByteBuf, WaveSync> CODEC = WaveState.CODEC.map(WaveSync::new, WaveSync::state);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * The team: the essences, what was bought, which elements were beaten, the next element, the rooms being
     * built, the gauntlet's powers unlocked, the monsters of the siege still alive.
     */
    public record TeamState(List<Integer> bank, long upgrades, int defeated, int element, int tsunamis, List<String> building, int powers,
            int alive) implements CustomPacketPayload {
        public static final Type<TeamState> TYPE = new Type<>(Tsunami.id("team"));
        public static final StreamCodec<ByteBuf, TeamState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), TeamState::bank,
                ByteBufCodecs.VAR_LONG, TeamState::upgrades,
                ByteBufCodecs.VAR_INT, TeamState::defeated,
                ByteBufCodecs.VAR_INT, TeamState::element,
                ByteBufCodecs.VAR_INT, TeamState::tsunamis,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), TeamState::building,
                ByteBufCodecs.VAR_INT, TeamState::powers,
                ByteBufCodecs.VAR_INT, TeamState::alive,
                TeamState::new);

        public int bank(int element) {
            return element >= 0 && element < this.bank.size() ? this.bank.get(element) : 0;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * An effect to show (see {@link com.tsunami.util.Fx}): {@code kind}, an entity and another one (-1 =
     * none), a point, a second point, a value.
     */
    public record Fx(int kind, int entity, int other, float x, float y, float z, float x2, float y2, float z2, float value)
            implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(Tsunami.id("fx"));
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

    /** Opens one of the bunker's screens ({@code kind}: see {@link com.tsunami.bunker.Screens}). */
    public record OpenScreen(int kind) implements CustomPacketPayload {
        public static final Type<OpenScreen> TYPE = new Type<>(Tsunami.id("open_screen"));
        public static final StreamCodec<ByteBuf, OpenScreen> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenScreen::kind,
                OpenScreen::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ client -> server

    /** Buy an upgrade at the console (its ordinal). */
    public record Buy(int upgrade) implements CustomPacketPayload {
        public static final Type<Buy> TYPE = new Type<>(Tsunami.id("buy"));
        public static final StreamCodec<ByteBuf, Buy> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Buy::upgrade,
                Buy::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Take something from a room ({@code screen} = the room's screen, {@code item} = the line). */
    public record Shop(int screen, int item) implements CustomPacketPayload {
        public static final Type<Shop> TYPE = new Type<>(Tsunami.id("shop"));
        public static final StreamCodec<ByteBuf, Shop> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Shop::screen,
                ByteBufCodecs.VAR_INT, Shop::item,
                Shop::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The power chosen on the gauntlet's wheel. */
    public record ChoosePower(int power) implements CustomPacketPayload {
        public static final Type<ChoosePower> TYPE = new Type<>(Tsunami.id("choose_power"));
        public static final StreamCodec<ByteBuf, ChoosePower> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ChoosePower::power,
                ChoosePower::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** On the elevator: +1 up, -1 down. */
    public record Elevator(int dir) implements CustomPacketPayload {
        public static final Type<Elevator> TYPE = new Type<>(Tsunami.id("elevator"));
        public static final StreamCodec<ByteBuf, Elevator> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Elevator::dir,
                Elevator::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(WaveSync.TYPE, WaveSync.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TeamState.TYPE, TeamState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenScreen.TYPE, OpenScreen.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Buy.TYPE, Buy.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Shop.TYPE, Shop.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChoosePower.TYPE, ChoosePower.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Elevator.TYPE, Elevator.CODEC);
    }

    /** Sends to a player only if their client has the mod. */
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
