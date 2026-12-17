package com.prigioni.prison;

import com.prigioni.ModSounds;
import com.prigioni.data.Side;
import com.prigioni.item.ModItems;
import com.prigioni.net.Sync;
import com.prigioni.server.ModRules;
import com.prigioni.util.Fx;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The safe of each prison: earning, paying, and the euros written the Italian way ("€ 1.250.000"). */
public final class Money {
    private Money() {
    }

    /** A price or an income of the table, times the gamerule {@code prigioni:money_percent}. */
    public static long scaled(MinecraftServer server, long base) {
        int pct = server.overworld().getGameRules().get(ModRules.MONEY_PERCENT);
        return Math.max(0L, base * pct / 100L);
    }

    public static String format(long euros) {
        String digits = Long.toString(Math.abs(euros));
        StringBuilder sb = new StringBuilder();
        int n = digits.length();
        for (int i = 0; i < n; i++) {
            sb.append(digits.charAt(i));
            int left = n - 1 - i;
            if (left > 0 && left % 3 == 0) {
                sb.append('.');
            }
        }
        return (euros < 0 ? "-€ " : "€ ") + sb;
    }

    /** Short: "€ 1,2 mln", "€ 45 mila". */
    public static String shortFormat(long euros) {
        if (euros >= 1_000_000L) {
            long tenths = euros / 100_000L;
            return "€ " + (tenths / 10) + (tenths % 10 != 0 ? "," + (tenths % 10) : "") + " mln";
        }
        if (euros >= 10_000L) {
            return "€ " + (euros / 1000L) + " mila";
        }
        return format(euros);
    }

    public static long cash(MinecraftServer server, Side side) {
        return PrisonData.get(server).prison(side).cash;
    }

    /** Adds money to a prison's safe ({@code earned}: it counts as earned, for the totals). */
    public static void add(MinecraftServer server, Side side, long euros, boolean earned) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        p.cash += euros;
        if (earned) {
            p.earned += euros;
        }
        data.changed();
        Sync.dirty();
    }

    /** Takes money from the safe: false (and nothing taken) if there is not enough. */
    public static boolean pay(MinecraftServer server, Side side, long euros) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        if (p.cash < euros) {
            return false;
        }
        p.cash -= euros;
        data.changed();
        Sync.dirty();
        return true;
    }

    /** Income for a prisoner locked in: money, the "+€ 150" above them and the banknotes flying, the till for the directors. */
    public static void income(MinecraftServer server, Side side, long euros, Entity at) {
        add(server, side, euros, true);
        Fx.money(at, euros);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (com.prigioni.data.ModData.directorSide(p) == side) {
                Fx.soundTo(p, euros >= 100_000L ? ModSounds.CASH_BIG : ModSounds.CASH, SoundSource.PLAYERS, 0.7F, 1.0F);
            }
        }
    }

    /** The banknotes for a sum, largest first (at most {@code maxStacks} stacks; the rest stays in the safe). */
    public static java.util.List<ItemStack> notes(long euros) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        long left = euros;
        for (Item note : ModItems.NOTES) {
            long v = ((com.prigioni.item.BanknoteItem) note).value;
            long n = left / v;
            while (n > 0) {
                int take = (int) Math.min(64, n);
                out.add(new ItemStack(note, take));
                n -= take;
                left -= take * v;
            }
        }
        return out;
    }
}
