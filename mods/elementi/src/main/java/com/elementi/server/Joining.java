package com.elementi.server;

import com.elementi.game.Match;
import com.elementi.game.MatchData;
import com.elementi.guide.Guide;
import com.elementi.net.Net;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Who joins gets the match and his element back; who does not have the mod is sent away after five seconds. */
public final class Joining {
    private Joining() {
    }

    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            WAITING.remove(handler.player.getUUID());
            Match.left(handler.player);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
        ServerTickEvents.END_SERVER_TICK.register(Joining::tick);
    }

    private static void tick(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Integer>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (ServerPlayNetworking.canSend(player, Net.GameState.TYPE)) {
                it.remove();
                Match.joined(server, player);
                Net.send(player, Match.state(server, MatchData.get(server)));
                Guide.sendTo(player);
            } else if (e.getValue() > 100) {
                it.remove();
                player.connection.disconnect(Component.literal(
                        "Questo mondo usa la mod Elementi: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Elementi mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }
}
