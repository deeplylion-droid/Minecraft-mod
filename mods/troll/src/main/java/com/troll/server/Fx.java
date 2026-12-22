package com.troll.server;

import com.troll.net.Net;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Sends what everybody should see and hear. */
public final class Fx {
    private Fx() {
    }

    private static final double RANGE = 96.0;

    public static void send(ServerLevel level, int kind, Entity about, Vec3 at, int data) {
        Net.Fx fx = new Net.Fx(kind, about == null ? -1 : about.getId(), at.x, at.y, at.z, data);
        for (ServerPlayer viewer : PlayerLookup.around(level, at, RANGE)) {
            if (ServerPlayNetworking.canSend(viewer, Net.Fx.TYPE)) {
                ServerPlayNetworking.send(viewer, fx);
            }
        }
        if (about instanceof ServerPlayer p && p.position().distanceTo(at) > RANGE && ServerPlayNetworking.canSend(p, Net.Fx.TYPE)) {
            ServerPlayNetworking.send(p, fx);
        }
    }

    public static void send(Entity about, int kind, int data) {
        if (about.level() instanceof ServerLevel level) {
            send(level, kind, about, about.position().add(0.0, about.getBbHeight() * 0.5, 0.0), data);
        }
    }

    /** Only to one player (his own screen). */
    public static void to(ServerPlayer p, int kind, int data) {
        if (ServerPlayNetworking.canSend(p, Net.Fx.TYPE)) {
            ServerPlayNetworking.send(p, new Net.Fx(kind, p.getId(), p.getX(), p.getY(), p.getZ(), data));
        }
    }

    public static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
