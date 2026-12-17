package com.prigioni.util;

import com.prigioni.net.Net;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/** Speech bubbles above the NPCs (client.fx.Bubbles draws them). The keys have variants: key.0, key.1, ... */
public final class Talk {
    private Talk() {
    }

    public static final int STYLE_SAY = 0;
    public static final int STYLE_SHOUT = 1;
    public static final int STYLE_WHISPER = 2;

    /** How many variants each key has (the rest has 3). */
    private static int variants(String key) {
        return switch (key) {
            case "prigioni.talk.guard_caught", "prigioni.talk.spoon_found" -> 3;
            case "prigioni.talk.riot", "prigioni.talk.escape", "prigioni.talk.free" -> 5;
            case "prigioni.talk.seller", "prigioni.talk.bandit", "prigioni.talk.boss" -> 4;
            default -> 3;
        };
    }

    public static void bubble(ServerLevel level, Entity speaker, String key, int ticks, int style, String... args) {
        int n = variants(key);
        String k = key + "." + RandomSource.create().nextInt(n);
        Net.Bubble b = new Net.Bubble(speaker.getId(), k, List.of(args), ticks, style);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(speaker) <= 48.0 * 48.0 && ServerPlayNetworking.canSend(p, Net.Bubble.TYPE)) {
                ServerPlayNetworking.send(p, b);
            }
        }
    }

    /** An exact key (no variants). */
    public static void say(ServerLevel level, Entity speaker, String key, int ticks, int style, String... args) {
        Net.Bubble b = new Net.Bubble(speaker.getId(), key, List.of(args), ticks, style);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(speaker) <= 48.0 * 48.0 && ServerPlayNetworking.canSend(p, Net.Bubble.TYPE)) {
                ServerPlayNetworking.send(p, b);
            }
        }
    }
}
