package com.letale.server;

import com.letale.guide.Guide;
import com.letale.net.Net;
import com.letale.run.Runs;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Who joins without the mod is sent away (the cinematic, the hearts, the guide are all on the client). */
public final class Joining {
    private Joining() {
    }

    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WAITING.remove(handler.player.getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(Joining::tick);
    }

    private static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<UUID, Integer>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (ServerPlayNetworking.canSend(player, Net.RunState.TYPE)) {
                it.remove();
                Guide.sendTo(player);
                Runs.joined(player);
            } else if (e.getValue() > 100) {
                it.remove();
                player.connection.disconnect(Component.literal(
                        "Questo mondo usa la mod Minecraft Letale: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Minecraft Letale mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }
}
