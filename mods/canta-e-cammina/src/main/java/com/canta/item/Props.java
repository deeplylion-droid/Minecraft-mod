package com.canta.item;

import com.canta.game.ShowData;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The microphone stays with the singer: she always has one while the show is on, nobody else does, and it is never on the ground. */
public final class Props {
    private Props() {
    }

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ItemEntity item && item.getItem().is(ModItems.MICROPHONE)) {
                item.discard();
            }
        });
    }

    /** Once a second. */
    public static void check(MinecraftServer server, ShowData d) {
        boolean show = d.phase != ShowData.Phase.IDLE;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isCreative() && !show) {
                // somebody is looking at it from the creative menu
                continue;
            }
            Inventory inventory = p.getInventory();
            boolean hers = show && d.isSinger(p.getUUID());
            int found = p.containerMenu.getCarried().is(ModItems.MICROPHONE) ? 1 : 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (inventory.getItem(i).is(ModItems.MICROPHONE) && (!hers || ++found > 1)) {
                    inventory.setItem(i, ItemStack.EMPTY);
                }
            }
            if (hers && found == 0 && p.isAlive()) {
                ItemStack mic = new ItemStack(ModItems.MICROPHONE);
                if (p.getOffhandItem().isEmpty()) {
                    p.setItemSlot(EquipmentSlot.OFFHAND, mic);
                } else {
                    inventory.add(mic);
                }
            }
        }
    }
}
