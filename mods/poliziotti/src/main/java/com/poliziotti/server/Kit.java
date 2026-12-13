package com.poliziotti.server;

import com.poliziotti.data.ModData;
import com.poliziotti.data.Stash;
import com.poliziotti.item.ModItems;
import com.poliziotti.role.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * What each cop starts with: the uniform on, the eight gadgets in the hotbar (handcuffs, weapon, pistol, badge,
 * whistle or megaphone, magnifier or scanner, radio, pet), the prisons in the last slot and the donuts. The gadgets
 * and the uniform (tag {@code poliziotti:kit}) are never lost: when a cop dies they are put aside and given back
 * when he comes back.
 */
public final class Kit {
    private Kit() {
    }

    /** Prisons in the kit: two cardboard boxes, or one laser cell. */
    public static int prisons(Tier tier) {
        return tier.rich() ? 1 : 2;
    }

    public static int donuts(Tier tier) {
        return tier.rich() ? 3 : 6;
    }

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p && !p.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
                stash(p);
            }
            return true;
        });
        ServerTickEvents.END_SERVER_TICK.register(Kit::tick);
    }

    /** Back in the game (respawned, or saved by a totem): the gadgets come back. */
    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isAlive() && !p.isDeadOrDying() && !ModData.stash(p).isEmpty()) {
                restore(p);
            }
        }
    }

    private static void stash(ServerPlayer p) {
        Inventory inv = p.getInventory();
        List<Stash.Entry> entries = new ArrayList<>(ModData.stash(p));
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.KIT)) {
                entries.add(new Stash.Entry(i, s.copy()));
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (!entries.isEmpty()) {
            p.setAttached(ModData.STASH, new Stash(entries));
        }
    }

    private static void restore(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (Stash.Entry e : ModData.stash(p)) {
            ItemStack s = e.stack().copy();
            if (e.slot() >= 0 && e.slot() < inv.getContainerSize() && inv.getItem(e.slot()).isEmpty()) {
                inv.setItem(e.slot(), s);
            } else {
                add(p, s);
            }
        }
        p.removeAttached(ModData.STASH);
        p.containerMenu.broadcastChanges();
    }

    /** Gives the whole kit (what is missing) and puts the uniform on. */
    public static void give(ServerPlayer p, Tier tier) {
        Inventory inv = p.getInventory();
        List<Item> gadgets = ModItems.kitOf(tier);
        int slot = 0;
        for (Item item : gadgets) {
            if (item == ModItems.STALE_DONUT || item == ModItems.GOLDEN_DONUT) {
                continue;
            }
            if (!has(p, item)) {
                ItemStack s = new ItemStack(item);
                if (inv.getItem(slot).isEmpty()) {
                    inv.setItem(slot, s);
                } else {
                    add(p, s);
                }
            }
            slot++;
        }
        Item prison = ModItems.prisonOf(tier);
        int have = count(p, prison);
        if (have < prisons(tier)) {
            ItemStack s = new ItemStack(prison, prisons(tier) - have);
            if (inv.getItem(8).isEmpty()) {
                inv.setItem(8, s);
            } else {
                add(p, s);
            }
        }
        Item donut = tier.rich() ? ModItems.GOLDEN_DONUT : ModItems.STALE_DONUT;
        int donuts = count(p, donut);
        if (donuts < donuts(tier)) {
            add(p, new ItemStack(donut, donuts(tier) - donuts));
        }
        List<Item> uniform = ModItems.uniformOf(tier);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            Item piece = uniform.get(i);
            ItemStack worn = p.getItemBySlot(slots[i]);
            if (worn.is(piece)) {
                continue;
            }
            // take it from the inventory if it is there, else a new one
            ItemStack s = ItemStack.EMPTY;
            for (int j = 0; j < inv.getNonEquipmentItems().size(); j++) {
                if (inv.getNonEquipmentItems().get(j).is(piece)) {
                    s = inv.removeItemNoUpdate(j);
                    break;
                }
            }
            if (s.isEmpty()) {
                s = new ItemStack(piece);
            }
            if (!worn.isEmpty()) {
                p.setItemSlot(slots[i], ItemStack.EMPTY);
                add(p, worn);
            }
            p.setItemSlot(slots[i], s);
        }
        p.containerMenu.broadcastChanges();
    }

    /** Takes away every gadget and uniform piece of the mod (changing cop, or no more a cop). */
    public static void take(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(ModItems.KIT)) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        p.removeAttached(ModData.STASH);
        p.containerMenu.broadcastChanges();
    }

    public static boolean has(ServerPlayer p, Item item) {
        return p.getInventory().contains(s -> s.is(item));
    }

    private static int count(ServerPlayer p, Item item) {
        int n = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(item)) {
                n += inv.getItem(i).getCount();
            }
        }
        return n;
    }

    private static void add(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) {
            p.spawnAtLocation((net.minecraft.server.level.ServerLevel) p.level(), s);
        }
    }
}
