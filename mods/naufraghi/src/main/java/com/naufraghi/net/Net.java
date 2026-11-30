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

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(SeaState.TYPE, SeaState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SharkNear.TYPE, SharkNear.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SharkBite.TYPE, SharkBite.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RaftShake.TYPE, RaftShake.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Struggle.TYPE, Struggle.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(Struggle.TYPE, (payload, context) -> {
            if (context.player().getVehicle() instanceof com.naufraghi.entity.Anaconda a) {
                a.struggle(context.player());
            }
        });
    }
}
