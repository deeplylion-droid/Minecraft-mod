package com.troll.server;

import com.troll.guide.Guide;
import com.troll.creature.CreatureFile;
import com.troll.arena.Arena;
import com.troll.config.TrollConfig;
import com.troll.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Joining: the tricks happen on the clients (inverted controls, sinking, the glitch on the screen), so
 * a player without the mod is sent back with a message; the others get the character file.
 */
public final class Joining {
    private Joining() {
    }

    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WAITING.remove(handler.player.getUUID()));
    }

    public static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = WAITING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            if (ServerPlayNetworking.canSend(p, Net.Config.TYPE)) {
                it.remove();
                ServerPlayNetworking.send(p, new Net.Config(TrollConfig.get()));
                ServerPlayNetworking.send(p, new Net.CreatureConfig(CreatureFile.server().text()));
                Arena.keepIn(p);
                Arena.tell(p);
                Guide.sendTo(p);
            } else if (e.getValue() > 100) {
                it.remove();
                p.connection.disconnect(Component.literal(
                        "Questo mondo usa la mod Troll: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Troll mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }

    public static void sendConfigToAll(MinecraftServer server) {
        Net.Config packet = new Net.Config(TrollConfig.get());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, Net.Config.TYPE)) {
                ServerPlayNetworking.send(p, packet);
            }
        }
    }

    /** The creature's file changed. */
    public static void sendCreatureToAll(MinecraftServer server) {
        Net.CreatureConfig packet = new Net.CreatureConfig(CreatureFile.server().text());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, Net.CreatureConfig.TYPE)) {
                ServerPlayNetworking.send(p, packet);
            }
        }
    }

    /** The arena opened, closed, or was flooded: everybody is told about the dimension he is in. */
    public static void sendArenaToAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Arena.tell(p);
        }
    }
}
