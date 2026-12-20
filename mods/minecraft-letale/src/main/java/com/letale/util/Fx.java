package com.letale.util;

import com.letale.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Server side: effects to show (client.fx draws them), only to clients that have the mod. */
public final class Fx {
    private Fx() {
    }

    /** The nuclear explosion at x y z, {@code value} = radius of the blast. */
    public static final int NUKE = 1;
    /** A sniper's shot from x y z to x2 y2 z2; {@code entity} = who shot, {@code other} = who was hit (-1 = nobody). */
    public static final int SHOT = 2;
    /** To one player: the screen shakes ({@code value} = strength). */
    public static final int SHAKE = 3;
    /** To one player: the screen flashes red ({@code value} = strength). */
    public static final int HURT = 4;
    /** Grit falls from the ceiling round x y z, {@code value} = radius: it is going to cave in. */
    public static final int DUST = 5;
    /** A pocket of gas opens at x y z, {@code value} = radius. */
    public static final int GAS = 6;
    /** {@code entity} throws up. */
    public static final int VOMIT = 7;
    /** Splinters go into {@code entity}'s hand. */
    public static final int SPLINTER = 8;
    /** An enderman throws {@code entity} up in the air. */
    public static final int TOSS = 9;
    /** {@code entity} gets a new heart. */
    public static final int HEART = 10;
    /** A spider's egg sac bursts at x y z. */
    public static final int EGG_BURST = 11;
    /** The leeches on {@code entity} fall off, burnt ({@code value} = how many). */
    public static final int LEECH_OFF = 12;
    /** A radioactive zone at x y z, {@code value} = radius, {@code x2} = seconds it lasts. */
    public static final int RADZONE = 13;
    /** To one player: a white flash (lightning very close). */
    public static final int FLASH = 15;
    /** {@code entity} coughs (green breath of the infected, or smoke of the gas). */
    public static final int COUGH = 16;
    /** A web ball hits at x y z. */
    public static final int WEB = 17;
    /** {@code entity} sneezes ({@code value} 0 = "ah... ah...", 1 = the sneeze). */
    public static final int SNEEZE = 18;
    /** {@code entity} scratches for {@code value} ticks (negative: the body, chickenpox; positive: the head, lice). */
    public static final int SCRATCH = 19;
    /** {@code entity} squats and does it (diarrhea, in time). */
    public static final int RELIEF = 20;
    /** {@code entity} did not make it (diarrhea): a brown cloud, flies. */
    public static final int ACCIDENT = 21;
    /** {@code entity} hiccups. */
    public static final int HICCUP = 22;
    /** A piece of a leper pops off at x y z ({@code value} = the part). */
    public static final int PIECE_POP = 23;
    /** A thrown piece hits someone at x y z. */
    public static final int BONK = 24;
    /** {@code entity}'s lice are cut away with shears. */
    public static final int SNIP = 25;
    /** To one player: you have to go, now ({@code value} = ticks to make it; 0 = over). */
    public static final int URGE = 26;
    /** {@code entity} feels a stab of pain (hemorrhoids, a cramp): hands to the hurt. */
    public static final int OUCH = 27;

    /** To everybody within {@code range} blocks of {@code at}. */
    public static void send(ServerLevel level, int kind, @Nullable Entity entity, @Nullable Entity other, Vec3 at, Vec3 at2, float value, double range) {
        Net.Fx fx = new Net.Fx(kind, entity == null ? -1 : entity.getId(), other == null ? -1 : other.getId(), (float) at.x, (float) at.y,
                (float) at.z, (float) at2.x, (float) at2.y, (float) at2.z, value);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(at) <= range * range && ServerPlayNetworking.canSend(p, Net.Fx.TYPE)) {
                ServerPlayNetworking.send(p, fx);
            }
        }
    }

    public static void send(ServerLevel level, int kind, @Nullable Entity entity, Vec3 at, float value, double range) {
        send(level, kind, entity, null, at, Vec3.ZERO, value, range);
    }

    public static void send(ServerLevel level, int kind, Entity entity, float value) {
        send(level, kind, entity, null, entity.position(), Vec3.ZERO, value, 64.0);
    }

    /** To one player only. */
    public static void to(ServerPlayer player, int kind, float value) {
        Net.send(player, new Net.Fx(kind, player.getId(), -1, (float) player.getX(), (float) player.getY(), (float) player.getZ(), 0, 0, 0, value));
    }
}
