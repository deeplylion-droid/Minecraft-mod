package com.ascensore.server;

import com.ascensore.game.Luggage;
import com.ascensore.game.Run;
import com.ascensore.lift.Lift;
import com.ascensore.net.Net;
import com.ascensore.people.Skins;
import com.ascensore.world.Tower;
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

/** Who joins gets the skins and his place in the lift back (or his things, if the lift has stopped); who does not have the mod is sent away after five seconds. */
public final class Joining {
    private Joining() {
    }

    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WAITING.remove(handler.player.getUUID()));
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
            if (ServerPlayNetworking.canSend(player, Net.Sync.TYPE)) {
                it.remove();
                Skins.sendTo(player);
                Run run = Run.get();
                if (run != null) {
                    run.join(player);
                } else {
                    Net.send(player, new Net.Sync(Lift.server()));
                    if (Luggage.has(player) || Tower.isHere(player.level())) {
                        Luggage.giveBack(player);
                    }
                }
            } else if (e.getValue() > 100) {
                it.remove();
                player.connection.disconnect(Component.literal(
                        "Questo mondo usa la mod Ultimo Ascensore: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Ultimo Ascensore mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }
}
