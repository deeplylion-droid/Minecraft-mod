package com.naufraghi.net;

import com.naufraghi.Naufraghi;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Packets of the mod. */
public final class Net {
    private Net() {
    }

    /** The wind and the current (sails, pennants, the wind indicator, debris drift). */
    public record SeaState(float windAngle, float windStrength, float currentAngle) implements CustomPacketPayload {
        public static final Type<SeaState> TYPE = new Type<>(Naufraghi.id("sea_state"));
        public static final StreamCodec<ByteBuf, SeaState> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, SeaState::windAngle, ByteBufCodecs.FLOAT, SeaState::windStrength, ByteBufCodecs.FLOAT, SeaState::currentAngle,
                SeaState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A shark has started circling you: the tension sting. */
    public record SharkNear(int shark) implements CustomPacketPayload {
        public static final Type<SharkNear> TYPE = new Type<>(Naufraghi.id("shark_near"));
        public static final StreamCodec<ByteBuf, SharkNear> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SharkNear::shark, SharkNear::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The shark got you: red water on the screen, a jolt. */
    public record SharkBite(int shark) implements CustomPacketPayload {
        public static final Type<SharkBite> TYPE = new Type<>(Naufraghi.id("shark_bite"));
        public static final StreamCodec<ByteBuf, SharkBite> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SharkBite::shark, SharkBite::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The shark tugs at the raft you stand on: the deck shakes. */
    public record RaftShake(int raft) implements CustomPacketPayload {
        public static final Type<RaftShake> TYPE = new Type<>(Naufraghi.id("raft_shake"));
        public static final StreamCodec<ByteBuf, RaftShake> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, RaftShake::raft, RaftShake::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The swallowed player hits from inside the anaconda (client to server). */
    public record Struggle() implements CustomPacketPayload {
        public static final Type<Struggle> TYPE = new Type<>(Naufraghi.id("struggle"));
        public static final StreamCodec<ByteBuf, Struggle> CODEC = StreamCodec.unit(new Struggle());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A hand on the volley ball (client to server): 0 a hit where you look, 1 a set, 2 a catch. */
    public record Volley(int ball, int kind) implements CustomPacketPayload {
        public static final Type<Volley> TYPE = new Type<>(Naufraghi.id("volley"));
        public static final StreamCodec<ByteBuf, Volley> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Volley::ball, ByteBufCodecs.VAR_INT, Volley::kind,
                Volley::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** "I grab the whale's back" (the client has checked that it is within reach). */
    public record WhaleRide(int whale) implements CustomPacketPayload {
        public static final Type<WhaleRide> TYPE = new Type<>(Naufraghi.id("whale_ride"));
        public static final StreamCodec<ByteBuf, WhaleRide> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WhaleRide::whale, WhaleRide::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The group's progress with Tobia: to everybody, when something changes and when they join. */
    public record QuestState(int chapter, int progress, boolean done, int shells, int rows, int daily, int dailyProgress, boolean dailyDone,
                             int day, int trophies, int sharks, int anacondas, int deaths, boolean rescued, int lastPinned, int stories)
            implements CustomPacketPayload {
        public static final Type<QuestState> TYPE = new Type<>(Naufraghi.id("quest_state"));
        public static final StreamCodec<ByteBuf, QuestState> CODEC = StreamCodec.of((buf, v) -> {
            ByteBufCodecs.VAR_INT.encode(buf, v.chapter);
            ByteBufCodecs.VAR_INT.encode(buf, v.progress);
            buf.writeBoolean(v.done);
            ByteBufCodecs.VAR_INT.encode(buf, v.shells);
            ByteBufCodecs.VAR_INT.encode(buf, v.rows);
            ByteBufCodecs.VAR_INT.encode(buf, v.daily + 1);
            ByteBufCodecs.VAR_INT.encode(buf, v.dailyProgress);
            buf.writeBoolean(v.dailyDone);
            ByteBufCodecs.VAR_INT.encode(buf, v.day);
            ByteBufCodecs.VAR_INT.encode(buf, v.trophies);
            ByteBufCodecs.VAR_INT.encode(buf, v.sharks);
            ByteBufCodecs.VAR_INT.encode(buf, v.anacondas);
            ByteBufCodecs.VAR_INT.encode(buf, v.deaths);
            buf.writeBoolean(v.rescued);
            ByteBufCodecs.VAR_INT.encode(buf, v.lastPinned + 1);
            ByteBufCodecs.VAR_INT.encode(buf, v.stories);
        }, buf -> new QuestState(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean(),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf) - 1,
                ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean(), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean(),
                ByteBufCodecs.VAR_INT.decode(buf) - 1, ByteBufCodecs.VAR_INT.decode(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Words in a bubble above an entity's head (Tobia): a translation key with its arguments (each one
     * is a translation key too when it starts with "@", else plain text), shown for {@code ticks};
     * {@code chat}: the line also goes in the chat of who is near (missions, not small talk).
     */
    public record Bubble(int entity, String key, java.util.List<String> args, int ticks, boolean chat) implements CustomPacketPayload {
        public static final Type<Bubble> TYPE = new Type<>(Naufraghi.id("bubble"));
        public static final StreamCodec<ByteBuf, Bubble> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Bubble::entity, ByteBufCodecs.STRING_UTF8, Bubble::key,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8)), Bubble::args, ByteBufCodecs.VAR_INT, Bubble::ticks,
                ByteBufCodecs.BOOL, Bubble::chat, Bubble::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Open the board's screen (right click on the board with nothing to deliver). */
    public record OpenBoard() implements CustomPacketPayload {
        public static final Type<OpenBoard> TYPE = new Type<>(Naufraghi.id("open_board"));
        public static final StreamCodec<ByteBuf, OpenBoard> CODEC = StreamCodec.unit(new OpenBoard());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * The ship on the horizon: its phase, when the phase began and how long it lasts, the stretch of sea
     * it covers in this phase and the headings it turns between. The clients draw it from this.
     */
    public record Ship(int phase, long start, int duration, double ax, double az, double bx, double bz, float yaw0, float yaw1)
            implements CustomPacketPayload {
        public static final Type<Ship> TYPE = new Type<>(Naufraghi.id("ship"));
        public static final StreamCodec<ByteBuf, Ship> CODEC = StreamCodec.of((buf, v) -> {
            ByteBufCodecs.VAR_INT.encode(buf, v.phase);
            buf.writeLong(v.start);
            ByteBufCodecs.VAR_INT.encode(buf, v.duration);
            buf.writeDouble(v.ax);
            buf.writeDouble(v.az);
            buf.writeDouble(v.bx);
            buf.writeDouble(v.bz);
            buf.writeFloat(v.yaw0);
            buf.writeFloat(v.yaw1);
        }, buf -> new Ship(ByteBufCodecs.VAR_INT.decode(buf), buf.readLong(), ByteBufCodecs.VAR_INT.decode(buf), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Rescued: the ending (titles, the group's numbers, the names of the castaways). */
    public record Ending(int day, int shells, int sharks, int anacondas, int deaths, java.util.List<String> names) implements CustomPacketPayload {
        public static final Type<Ending> TYPE = new Type<>(Naufraghi.id("ending"));
        public static final StreamCodec<ByteBuf, Ending> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ending::day, ByteBufCodecs.VAR_INT, Ending::shells, ByteBufCodecs.VAR_INT, Ending::sharks,
                ByteBufCodecs.VAR_INT, Ending::anacondas, ByteBufCodecs.VAR_INT, Ending::deaths,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(32)), Ending::names, Ending::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The shipwreck scene of the first entrance: black, the storm, the eyes opening on the sand ({@code ticks} in all). */
    public record Intro(int ticks) implements CustomPacketPayload {
        public static final Type<Intro> TYPE = new Type<>(Naufraghi.id("intro"));
        public static final StreamCodec<ByteBuf, Intro> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Intro::ticks, Intro::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Somebody blew the conch horn: a marker towards them on the others' screens. */
    public record Ping(String name, double x, double y, double z) implements CustomPacketPayload {
        public static final Type<Ping> TYPE = new Type<>(Naufraghi.id("ping"));
        public static final StreamCodec<ByteBuf, Ping> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Ping::name,
                ByteBufCodecs.DOUBLE, Ping::x, ByteBufCodecs.DOUBLE, Ping::y, ByteBufCodecs.DOUBLE, Ping::z, Ping::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The storm: how hard it blows (0 none, 1 full), where the wind goes, a gust starting now. */
    public record Storm(float strength, float windAngle, boolean gust) implements CustomPacketPayload {
        public static final Type<Storm> TYPE = new Type<>(Naufraghi.id("storm"));
        public static final StreamCodec<ByteBuf, Storm> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Storm::strength,
                ByteBufCodecs.FLOAT, Storm::windAngle, ByteBufCodecs.BOOL, Storm::gust, Storm::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Shakes the camera of the receiving player (the wreck's crash, a blast). */
    public record Shake(float strength, int ticks) implements CustomPacketPayload {
        public static final Type<Shake> TYPE = new Type<>(Naufraghi.id("shake"));
        public static final StreamCodec<ByteBuf, Shake> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Shake::strength,
                ByteBufCodecs.VAR_INT, Shake::ticks, Shake::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * The pirate ship as the clients draw it while it is not blocks: sailing in from the horizon, or going
     * down after the fight (phase of {@link com.naufraghi.escape.Pirates}); (ax, az) to (bx, bz) is where the
     * model's origin goes, yaw0 to yaw1 its heading.
     */
    public record PirateShip(int phase, long start, int duration, double ax, double az, double bx, double bz, float yaw0, float yaw1)
            implements CustomPacketPayload {
        public static final Type<PirateShip> TYPE = new Type<>(Naufraghi.id("pirate_ship"));
        public static final StreamCodec<ByteBuf, PirateShip> CODEC = StreamCodec.of((buf, v) -> {
            ByteBufCodecs.VAR_INT.encode(buf, v.phase);
            buf.writeLong(v.start);
            ByteBufCodecs.VAR_INT.encode(buf, v.duration);
            buf.writeDouble(v.ax);
            buf.writeDouble(v.az);
            buf.writeDouble(v.bx);
            buf.writeDouble(v.bz);
            buf.writeFloat(v.yaw0);
            buf.writeFloat(v.yaw1);
        }, buf -> new PirateShip(ByteBufCodecs.VAR_INT.decode(buf), buf.readLong(), ByteBufCodecs.VAR_INT.decode(buf), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The buildings nobody can dig into (flattened boxes: min x, y, z, max x, y, z). */
    public record VaultBoxes(int[] boxes) implements CustomPacketPayload {
        public static final Type<VaultBoxes> TYPE = new Type<>(Naufraghi.id("vault_boxes"));
        public static final StreamCodec<ByteBuf, VaultBoxes> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list())
                .map(l -> l.stream().mapToInt(Integer::intValue).toArray(), a -> java.util.Arrays.stream(a).boxed().toList()), VaultBoxes::boxes, VaultBoxes::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Shakes a player's camera. */
    public static void shake(net.minecraft.server.level.ServerPlayer player, int ticks, float strength) {
        send(player, new Shake(strength, ticks));
    }

    /** What the clients need to know of the wreck: where it is and what has been opened or fixed. */
    public record WreckState(boolean placed, long origin, int rotation, int jammed, boolean cabinOpen, int patched, int drained, boolean handle)
            implements CustomPacketPayload {
        public static final Type<WreckState> TYPE = new Type<>(Naufraghi.id("wreck_state"));
        public static final StreamCodec<ByteBuf, WreckState> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeBoolean(v.placed);
            buf.writeLong(v.origin);
            ByteBufCodecs.VAR_INT.encode(buf, v.rotation);
            ByteBufCodecs.VAR_INT.encode(buf, v.jammed);
            buf.writeBoolean(v.cabinOpen);
            ByteBufCodecs.VAR_INT.encode(buf, v.patched);
            ByteBufCodecs.VAR_INT.encode(buf, v.drained);
            buf.writeBoolean(v.handle);
        }, buf -> new WreckState(buf.readBoolean(), buf.readLong(), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                buf.readBoolean(), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Sends to a player only if their client has the mod. */
    public static void send(net.minecraft.server.level.ServerPlayer player, CustomPacketPayload payload) {
        if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, payload.type())) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
        }
    }

    /** Sends to everybody within {@code range} blocks of a point. */
    public static void sendNear(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.Vec3 at, double range, CustomPacketPayload payload) {
        for (net.minecraft.server.level.ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(at) < range * range) {
                send(p, payload);
            }
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(QuestState.TYPE, QuestState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Bubble.TYPE, Bubble.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenBoard.TYPE, OpenBoard.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Ship.TYPE, Ship.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Ending.TYPE, Ending.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Intro.TYPE, Intro.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Ping.TYPE, Ping.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Storm.TYPE, Storm.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SeaState.TYPE, SeaState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SharkNear.TYPE, SharkNear.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SharkBite.TYPE, SharkBite.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RaftShake.TYPE, RaftShake.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Shake.TYPE, Shake.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WreckState.TYPE, WreckState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(VaultBoxes.TYPE, VaultBoxes.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PirateShip.TYPE, PirateShip.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Struggle.TYPE, Struggle.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(Struggle.TYPE, (payload, context) -> {
            if (context.player().getVehicle() instanceof com.naufraghi.entity.Anaconda a) {
                a.struggle(context.player());
            }
        });
        PayloadTypeRegistry.serverboundPlay().register(WhaleRide.TYPE, WhaleRide.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(WhaleRide.TYPE, (payload, context) -> {
            if (context.player().level().getEntity(payload.whale()) instanceof com.naufraghi.entity.Whale whale) {
                whale.grab(context.player());
            }
        });
        PayloadTypeRegistry.serverboundPlay().register(Volley.TYPE, Volley.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(Volley.TYPE, (payload, context) -> {
            if (context.player().level().getEntity(payload.ball()) instanceof com.naufraghi.entity.VolleyBall ball) {
                ball.hand(context.player(), payload.kind());
            }
        });
    }
}
