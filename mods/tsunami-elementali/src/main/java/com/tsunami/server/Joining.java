package com.tsunami.server;

import com.tsunami.data.ModData;
import com.tsunami.game.TsunamiData;
import com.tsunami.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;

import com.tsunami.game.Game;
import com.tsunami.net.Net;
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

/** Who joins without the mod is sent away (the wave, the flood and the bunker's screens are on the client). */
public final class Joining {
    private Joining() {
    }

    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WAITING.remove(handler.player.getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(Joining::tick);
    }

    /** Who joins before the bunker exists gets the kit (once): with it the bunker builds itself where it is used. */
    public static void giveKit(ServerPlayer player) {
        TsunamiData d = TsunamiData.get(player.level().getServer());
        if (d.bunker || Boolean.TRUE.equals(player.getAttached(ModData.KIT_GIVEN)) || player.getInventory().contains(new ItemStack(ModItems.KIT_BUNKER))) {
            return;
        }
        player.setAttached(ModData.KIT_GIVEN, true);
        ItemStack kit = new ItemStack(ModItems.KIT_BUNKER);
        if (!player.getInventory().add(kit)) {
            player.spawnAtLocation((net.minecraft.server.level.ServerLevel) player.level(), kit);
        }
        player.sendSystemMessage(Component.translatable("tsunami.kit.given").withStyle(ChatFormatting.AQUA));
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
            if (ServerPlayNetworking.canSend(player, Net.WaveSync.TYPE)) {
                it.remove();
                Game.sendTo(player);
                giveKit(player);
            } else if (e.getValue() > 100) {
                it.remove();
                player.connection.disconnect(Component.literal(
                        "Questo mondo usa la mod Tsunami Elementali: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Tsunami Elementali mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }
}
