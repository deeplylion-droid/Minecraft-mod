package com.poliziotti.util;

import com.poliziotti.net.Net;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Server side: effects to show and words to say (client.fx draws them). Only to clients that have the mod. */
public final class Fx {
    private Fx() {
    }

    /** The taser's darts fly from the shooter ({@code entity}) to x y z; {@code other} = who they stick in (or -1). */
    public static final int TASER = 1;
    /** The scanner's ring goes out from {@code entity}, {@code value} = radius. */
    public static final int SCAN = 2;
    /** The megaphone's shout: a ring of sound from {@code entity}. */
    public static final int SHOUT = 3;
    /** An arrest: gold sparkles and a flash ({@code value} 1) or a sad puff of string ({@code value} 0) around {@code entity}. */
    public static final int ARREST = 4;
    /** The mugshot flash at x y z. */
    public static final int FLASH = 5;
    /** To one player: the screen shakes ({@code value} = strength). */
    public static final int SHAKE = 6;
    /** To one player: a red flash, hit by a crook ({@code value} = strength). */
    public static final int HURT = 7;
    /** The string snaps: bits of string fly from {@code entity}. */
    public static final int SNAP = 8;
    /** The cardboard prison is torn open: bits of cardboard at x y z. */
    public static final int RIP = 9;
    /** The golden badge shines in {@code entity}'s hand. */
    public static final int BADGE = 10;
    /** A villager is redeemed: hearts and a halo of light at {@code entity}. */
    public static final int REDEEMED = 11;
    /** The water pistol's jet hits at x y z. */
    public static final int SPLASH = 12;
    /** Spray paint from {@code entity}'s hand to x y z. */
    public static final int SPRAY = 13;
    /** A smoke bomb going off at x y z ({@code value} = radius). */
    public static final int SMOKE = 14;
    /** A pet appears or is called: a puff at x y z. */
    public static final int POOF = 15;

    /** To everybody within {@code range} blocks of {@code at}. */
    public static void send(ServerLevel level, int kind, @Nullable Entity entity, @Nullable Entity other, Vec3 at, float value, double range) {
        Net.Fx fx = new Net.Fx(kind, entity == null ? -1 : entity.getId(), other == null ? -1 : other.getId(), (float) at.x, (float) at.y,
                (float) at.z, value);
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
            ServerPlayNetworking.send(player, new Net.Fx(kind, player.getId(), -1, (float) player.getX(), (float) player.getY(), (float) player.getZ(),
                    value));
        }
    }

    /** Sets an entity's speed and tells the clients (players move themselves: they need to be told). */
    public static void push(Entity e, Vec3 velocity) {
        e.setDeltaMovement(velocity);
        e.needsSync = true;
        if (e instanceof ServerPlayer p) {
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
        }
    }

    // ------------------------------------------------------------------ speech bubbles

    public static final int STYLE_SAY = 0;
    /** The megaphone: big, bold, red and white. */
    public static final int STYLE_SHOUT = 1;
    /** A villager in trouble. */
    public static final int STYLE_HELP = 2;
    /** The magnifying glass says: guilty (to the cop only). */
    public static final int STYLE_GUILTY = 3;
    /** The magnifying glass says: innocent (to the cop only). */
    public static final int STYLE_INNOCENT = 4;
    /** A laugh. */
    public static final int STYLE_LAUGH = 5;

    /** Words above {@code speaker}'s head for everybody within 48 blocks: {@code key} gets a random variant 0..{@code variants}-1. */
    public static void say(Entity speaker, String key, int variants, int ticks, int style, String... args) {
        if (!(speaker.level() instanceof ServerLevel level)) {
            return;
        }
        String k = variants > 1 ? key + "." + RandomSource.create().nextInt(variants) : key;
        Net.Bubble b = new Net.Bubble(speaker.getId(), k, List.of(args), ticks, style);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(speaker) <= 48.0 * 48.0 && ServerPlayNetworking.canSend(p, Net.Bubble.TYPE)) {
                ServerPlayNetworking.send(p, b);
            }
        }
    }

    /** Words above {@code speaker}'s head that only {@code to} sees. */
    public static void sayTo(ServerPlayer to, Entity speaker, String key, int ticks, int style, String... args) {
        if (ServerPlayNetworking.canSend(to, Net.Bubble.TYPE)) {
            ServerPlayNetworking.send(to, new Net.Bubble(speaker.getId(), key, List.of(args), ticks, style));
        }
    }
}
