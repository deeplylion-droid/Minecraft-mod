package com.troll.creature;

import com.troll.net.Net;
import com.troll.server.Fx;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What the clients show about the creature: a mouthful ("+4 Merluzzo"), a wave, crushed blocks. */
final class CreatureFx {
    private CreatureFx() {
    }

    static void ate(ServerPlayer p, double points, Component what, Vec3 at) {
        if (ServerPlayNetworking.canSend(p, Net.Ate.TYPE)) {
            ServerPlayNetworking.send(p, new Net.Ate((float) points, what));
        }
        Fx.send(p.level(), Net.GULP, p, at, (int) Math.round(points * 10.0));
    }

    static void wave(ServerLevel level, ServerPlayer by, Vec3 at, double radius) {
        Net.Wave w = new Net.Wave(by.getId(), at.x, at.y, at.z, (float) radius);
        for (ServerPlayer viewer : PlayerLookup.around(level, at, 128.0)) {
            if (ServerPlayNetworking.canSend(viewer, Net.Wave.TYPE)) {
                ServerPlayNetworking.send(viewer, w);
            }
        }
    }
}
