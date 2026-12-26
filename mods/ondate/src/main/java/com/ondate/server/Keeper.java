package com.ondate.server;

import com.ondate.abyss.Abyss;
import com.ondate.item.ModItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Who dies keeps the director's remote: it is taken out of the inventory before the drops and given back at the
 * respawn (also to a spectator: he opens it with its key, and has it in hand again when the game is over).
 */
public final class Keeper {
    private Keeper() {
    }

    private static final Map<UUID, Integer> KEPT = new HashMap<>();

    public static void init() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> giveBack(newPlayer));
        // who dies in the abyss drops nothing (see PlayerMixin): the new player has it all
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            if (!alive && oldPlayer.level().dimension() == Abyss.DIMENSION) {
                newPlayer.getInventory().replaceWith(oldPlayer.getInventory());
                newPlayer.experienceLevel = oldPlayer.experienceLevel;
                newPlayer.totalExperience = oldPlayer.totalExperience;
                newPlayer.experienceProgress = oldPlayer.experienceProgress;
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> KEPT.clear());
    }

    /** Before the drops of a death. */
    public static void stash(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(ModItems.TELECOMANDO)) {
                n += stack.getCount();
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        if (n > 0) {
            KEPT.merge(player.getUUID(), n, Integer::sum);
        }
    }

    private static void giveBack(ServerPlayer player) {
        Integer n = KEPT.remove(player.getUUID());
        if (n == null) {
            return;
        }
        for (int i = 0; i < n; i++) {
            ItemStack stack = new ItemStack(ModItems.TELECOMANDO);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
    }
}
