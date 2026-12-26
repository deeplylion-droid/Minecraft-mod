package com.soldi.economy;

import com.soldi.config.PriceList;
import com.soldi.game.Match;
import com.soldi.game.MatchData;
import com.soldi.game.Wallet;
import com.soldi.item.BanknoteItem;
import com.soldi.net.Net;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The only place where a wallet changes. Every movement goes on the player's receipt and pops up above his
 * head for who is near; who is left with nothing (banknotes in the pocket included) is out.
 */
public final class Till {
    private Till() {
    }

    /** The wallet of a player who is in the match now (null = nothing costs him anything). */
    public static @Nullable Wallet wallet(ServerPlayer p) {
        MatchData d = MatchData.get(p.level().getServer());
        if (!d.running()) {
            return null;
        }
        Wallet w = d.wallets.get(p.getUUID());
        return w == null || w.out ? null : w;
    }

    /** What something costs now: the price of the list times the running event (never below 1 if it is not free). */
    public static int cost(MatchData d, int price) {
        if (price <= 0 || d.costFactor <= 0.0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(price * d.costFactor));
    }

    /** The player pays for something he did, at today's prices. */
    public static void charge(ServerPlayer p, Reason reason, int price, Component what) {
        Wallet w = wallet(p);
        MatchData d = MatchData.get(p.level().getServer());
        if (w == null || d.paused || p.isCreative() || p.isSpectator()) {
            return;
        }
        int amount = cost(d, price);
        if (amount > 0) {
            take(p, w, reason, amount, what);
        }
    }

    /** Takes exactly {@code amount}. Returns true if it left him with nothing (he is out now). */
    public static boolean take(ServerPlayer p, Wallet w, Reason reason, int amount, Component what) {
        MatchData d = MatchData.get(p.level().getServer());
        if (w.out || amount <= 0) {
            return false;
        }
        w.balance -= amount;
        if (w.balance <= 0) {
            // the last banknotes in the pocket save him
            int found = BanknoteItem.empty(p, d.serial, 1 - w.balance);
            if (found > 0) {
                w.balance += found;
                move(p, w, Reason.CASH_IN, found, Component.translatable("soldi.receipt.pocket"));
            }
        }
        boolean broke = w.balance <= 0;
        if (broke) {
            w.balance = 0;
        }
        w.spent += amount;
        w.byReason[reason.ordinal()] += amount;
        d.changed();
        show(p, w, reason, -amount, what);
        Match.syncSoon();
        if (broke) {
            Match.eliminate(p.level().getServer(), w, p, reason);
        }
        return broke;
    }

    /** The player earned something by playing (nothing while the match is paused). */
    public static void earn(ServerPlayer p, Reason reason, int amount, Component what) {
        MatchData d = MatchData.get(p.level().getServer());
        if (!d.paused && !p.isCreative() && !p.isSpectator()) {
            give(p, reason, amount, what);
        }
    }

    /** The player gets money. */
    public static void give(ServerPlayer p, Reason reason, int amount, Component what) {
        Wallet w = wallet(p);
        if (w != null) {
            give(p.level().getServer(), w, reason, amount, what);
        }
    }

    /** The wallet gets money, also while its owner is away. */
    public static void give(MinecraftServer server, Wallet w, Reason reason, int amount, Component what) {
        if (w.out || amount <= 0) {
            return;
        }
        w.balance += amount;
        if (reason.counts()) {
            w.earned += amount;
            w.byReason[reason.ordinal()] += amount;
        }
        MatchData.get(server).changed();
        ServerPlayer p = server.getPlayerList().getPlayer(w.id);
        if (p != null) {
            show(p, w, reason, amount, what);
        }
        Match.syncSoon();
    }

    /** From the pocket to the wallet or back: a line on the receipt, nothing earned or spent. */
    public static void move(ServerPlayer p, Wallet w, Reason reason, int amount, Component what) {
        MatchData.get(p.level().getServer()).changed();
        show(p, w, reason, amount, what);
        Match.syncSoon();
    }

    private static void show(ServerPlayer p, Wallet w, Reason reason, int amount, Component what) {
        Net.send(p, new Net.Receipt(reason.ordinal(), amount, Math.max(0, w.balance), what));
        if (reason.counts()) {
            Net.Pop pop = new Net.Pop(p.getId(), amount);
            for (ServerPlayer other : PlayerLookup.tracking(p)) {
                Net.send(other, pop);
            }
        }
        if (w.balance > 0 && w.balance <= PriceList.get().nearlyBroke && amount < 0) {
            com.soldi.Soldi.LOG.info("{} is nearly broke: {} left", w.name, w.balance);
        }
    }
}
