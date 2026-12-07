package com.natale.server;

import com.natale.item.GiftSackItem;
import com.natale.item.ModComponents;
import com.natale.item.ModItems;
import com.natale.role.ModData;
import com.natale.role.Role;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What every role starts with. Santa: the gift sack, the naughty list and gingerbread; the elves:
 * gingerbread and candies. Santa never stays without his sack and list: if he dies without them he gets
 * them back (the sack nearly empty).
 */
public final class Kit {
    private Kit() {
    }

    public static void init() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
            if (!alive && ModData.isSanta(player)) {
                if (!has(player, ModItems.GIFT_SACK)) {
                    ItemStack sack = new ItemStack(ModItems.GIFT_SACK);
                    sack.set(ModComponents.CHARGES, 1);
                    player.getInventory().add(sack);
                }
                if (!has(player, ModItems.NAUGHTY_LIST)) {
                    player.getInventory().add(new ItemStack(ModItems.NAUGHTY_LIST));
                }
            }
        });
    }

    public static void give(ServerPlayer player, Role role) {
        if (role.isSanta()) {
            if (!has(player, ModItems.GIFT_SACK)) {
                ItemStack sack = new ItemStack(ModItems.GIFT_SACK);
                sack.set(ModComponents.CHARGES, GiftSackItem.START);
                add(player, sack);
            }
            if (!has(player, ModItems.NAUGHTY_LIST)) {
                add(player, new ItemStack(ModItems.NAUGHTY_LIST));
            }
            add(player, new ItemStack(ModItems.GINGERBREAD, 6));
        } else {
            add(player, new ItemStack(ModItems.GINGERBREAD, 4));
            add(player, new ItemStack(ModItems.CANDY, 6));
        }
    }

    private static boolean has(ServerPlayer player, Item item) {
        return player.getInventory().contains(s -> s.is(item));
    }

    private static void add(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.spawnAtLocation(player.level(), stack);
        }
    }
}
