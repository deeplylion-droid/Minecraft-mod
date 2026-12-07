package com.natale.util;

import com.natale.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Server side: effects to show (client.fx.FxClient draws them). Only to clients that have the mod. */
public final class Fx {
    private Fx() {
    }

    public static final int SPANK = 1;
    public static final int CONFETTI = 2;
    public static final int COAL = 3;
    public static final int HO_HO_HO = 4;
    public static final int FART = 5;
    public static final int BELLY = 6;
    public static final int BAUBLE = 7;
    public static final int STAR_HIT = 8;
    public static final int POOP = 9;
    /** To one player: the screen shakes ({@code value} = strength). */
    public static final int SHAKE = 10;
    /** To one player: reindeer poop on the screen ({@code value} = how much). */
    public static final int DIRTY = 11;
    public static final int NUT_CRIT = 12;
    public static final int HOOK = 13;
    public static final int STINK = 14;
    public static final int GIFT_BOOM = 15;
    public static final int SLEIGH_BOOST = 16;
    public static final int VICTORY = 17;
    public static final int FROST = 18;

    /** To everybody within {@code range} blocks of {@code at}. */
    public static void send(ServerLevel level, int kind, @Nullable Entity entity, @Nullable Entity other, Vec3 at, float value, double range) {
        Net.Fx fx = new Net.Fx(kind, entity == null ? -1 : entity.getId(), other == null ? -1 : other.getId(), (float) at.x, (float) at.y, (float) at.z, value);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(at) <= range * range && ServerPlayNetworking.canSend(p, Net.Fx.TYPE)) {
                ServerPlayNetworking.send(p, fx);
            }
        }
    }

    public static void send(ServerLevel level, int kind, Entity entity, float value) {
        send(level, kind, entity, null, entity.position(), value, 96.0);
    }

    /** To one player only. */
    public static void to(ServerPlayer player, int kind, float value) {
        if (ServerPlayNetworking.canSend(player, Net.Fx.TYPE)) {
            ServerPlayNetworking.send(player, new Net.Fx(kind, player.getId(), -1, (float) player.getX(), (float) player.getY(), (float) player.getZ(), value));
        }
    }

    /** Sets an entity's speed and tells the clients (players move themselves: they need to be told). */
    public static void push(Entity e, Vec3 velocity) {
        e.setDeltaMovement(velocity);
        e.needsSync = true;
        e.syncVelocity = true;
        if (e instanceof ServerPlayer p) {
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
        }
    }
}
