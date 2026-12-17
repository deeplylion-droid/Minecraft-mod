package com.prigioni.server;

import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.item.ModItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What a director carries: the phone, a baton, handcuffs; the rich one also a rifle and a bulletproof vest. */
public final class Kit {
    private Kit() {
    }

    public static void init() {
        // after a death the phone (and the rest) comes back
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            Side side = ModData.directorSide(newPlayer);
            if (side != null) {
                give(newPlayer, side, false);
            }
        });
    }

    /** Gives what is missing ({@code all}: also the things a director may have used up). */
    public static void give(ServerPlayer p, Side side, boolean all) {
        add(p, ModItems.PHONE, 1);
        add(p, ModItems.BATON, 1);
        add(p, ModItems.HANDCUFFS, 4);
        if (side == Side.RICH) {
            add(p, ModItems.RIFLE, 1);
            if (all && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.VEST));
            }
        }
    }

    private static void add(ServerPlayer p, Item item, int count) {
        if (p.getInventory().contains(s -> s.is(item))) {
            return;
        }
        ItemStack s = new ItemStack(item, count);
        if (!p.getInventory().add(s)) {
            p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** Takes the director's things away (the role changed). */
    public static void take(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ModItems.PHONE) || s.is(ModItems.RIFLE) || s.is(ModItems.BATON) || s.is(ModItems.HANDCUFFS)) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
    }
}
