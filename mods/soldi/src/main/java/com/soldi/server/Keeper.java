package com.soldi.server;

import com.soldi.item.ModItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The director's remote is never dropped: it is put aside before the drops and given back at the respawn. */
public final class Keeper {
    private Keeper() {
    }

    private static final Map<UUID, Integer> KEPT = new HashMap<>();

    public static void init() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> giveBack(newPlayer));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> KEPT.clear());
    }

    /** Before the drops of a death (or of a bankruptcy). */
    public static void stash(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(ModItems.REMOTE)) {
                n += stack.getCount();
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        if (n > 0) {
            KEPT.merge(player.getUUID(), n, Integer::sum);
        }
    }

    public static void giveBack(ServerPlayer player) {
        if (KEPT.remove(player.getUUID()) != null) {
            ModItems.giveRemote(player);
        }
    }
}
