package com.soldi.economy;

import com.soldi.config.PriceList;
import com.soldi.game.MatchData;
import com.soldi.game.Wallet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What costs money: eating, sleeping, crafting, going through a portal, coming back after a death. The game's
 * hooks only write the bill down; it is paid at the end of the tick, when nothing is half done any more (who
 * goes broke drops everything he has).
 */
public final class Expenses {
    private Expenses() {
    }

    private record Bill(UUID player, Reason reason, int price, Component what) {
    }

    private static final List<Bill> BILLS = new ArrayList<>();
    /** What was already crafted (and billed) by a player in this tick: one click pays once. */
    private static final Set<String> CRAFTED = new HashSet<>();

    public static void init() {
        EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer p) {
                slept(p);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            // "alive" = coming back from the End: that is no death
            if (!alive) {
                bill(newPlayer, Reason.RESPAWN, PriceList.get().respawn, Component.translatable("soldi.receipt.respawn"));
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            BILLS.clear();
            CRAFTED.clear();
        });
    }

    private static void bill(ServerPlayer p, Reason reason, int price, Component what) {
        if (price > 0 && Till.wallet(p) != null) {
            BILLS.add(new Bill(p.getUUID(), reason, price, what));
        }
    }

    /** Pays what was written down in this tick. */
    public static void settle(MinecraftServer server) {
        CRAFTED.clear();
        if (BILLS.isEmpty()) {
            return;
        }
        List<Bill> now = List.copyOf(BILLS);
        BILLS.clear();
        for (Bill b : now) {
            ServerPlayer p = server.getPlayerList().getPlayer(b.player);
            if (p != null) {
                Till.charge(p, b.reason, b.price, b.what);
            }
        }
    }

    /** Something was eaten. */
    public static void ate(ServerPlayer p, ItemStack food) {
        bill(p, Reason.EAT, PriceList.get().foodPrice(food), food.getItemName());
    }

    /** One recipe was made ({@code made} is what came out). */
    public static void crafted(ServerPlayer p, ItemStack made) {
        PriceList list = PriceList.get();
        Item item = made.getItem();
        if (!list.craftEach && !CRAFTED.add(p.getUUID() + ":" + BuiltInRegistries.ITEM.getKey(item))) {
            return;
        }
        bill(p, Reason.CRAFT, list.craftPrice(made), made.getItemName());
    }

    /** He went to bed: paid once a night. */
    private static void slept(ServerPlayer p) {
        Wallet w = Till.wallet(p);
        if (w == null) {
            return;
        }
        MatchData d = MatchData.get(p.level().getServer());
        long night = p.level().getServer().overworld().getGameTime() - w.night;
        if (w.night >= 0 && night >= 0 && night < 12_000L) {
            return;
        }
        w.night = p.level().getServer().overworld().getGameTime();
        d.changed();
        bill(p, Reason.SLEEP, PriceList.get().sleep, Component.translatable("soldi.receipt.sleep"));
    }

    /** He came out of a portal in another world. */
    public static void crossed(ServerPlayer p, ServerLevel from) {
        ResourceKey<Level> a = from.dimension();
        ResourceKey<Level> b = p.level().dimension();
        if (a == b) {
            return;
        }
        if (a == Level.END || b == Level.END) {
            bill(p, Reason.END, PriceList.get().endPortal, Component.translatable("soldi.receipt.end"));
        } else {
            bill(p, Reason.NETHER, PriceList.get().netherPortal, Component.translatable("soldi.receipt.nether"));
        }
    }
}
