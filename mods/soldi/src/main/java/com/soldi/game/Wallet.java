package com.soldi.game;

import com.soldi.economy.Reason;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;

/** One player's money and how it went. */
public final class Wallet {
    public final UUID id;
    public String name;
    public int balance;
    /** What he started with. */
    public int start;
    public int earned;
    public int spent;
    /** What he spent (and earned) for each reason. */
    public final int[] byReason = new int[Reason.values().length];
    /** Out of the match: when (1 = the first), and the game mode to give back at the end. */
    public boolean out;
    public int outNumber;
    public GameType mode = GameType.SURVIVAL;
    /** Won the match. */
    public boolean winner;
    /** Money in banknotes counted at the end of the match. */
    public int cash;
    /** Ticks away from the server. */
    public long away;
    /** The night (day number) he already paid the bed for. */
    public long night = -1;
    /** Came in the middle of a match he may only watch. */
    public boolean watcher;

    public Wallet(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    Wallet(UUID id, CompoundTag t) {
        this.id = id;
        this.name = t.getStringOr("name", "?");
        this.balance = t.getIntOr("balance", 0);
        this.start = t.getIntOr("start", 0);
        this.earned = t.getIntOr("earned", 0);
        this.spent = t.getIntOr("spent", 0);
        int[] reasons = t.getIntArray("reasons").orElse(new int[0]);
        System.arraycopy(reasons, 0, this.byReason, 0, Math.min(reasons.length, this.byReason.length));
        this.out = t.getBooleanOr("out", false);
        this.outNumber = t.getIntOr("out_number", 0);
        this.mode = GameType.byId(t.getIntOr("mode", 0));
        this.winner = t.getBooleanOr("winner", false);
        this.cash = t.getIntOr("cash", 0);
        this.away = t.getLongOr("away", 0L);
        this.night = t.getLongOr("night", -1L);
        this.watcher = t.getBooleanOr("watcher", false);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", this.id.toString());
        t.putString("name", this.name);
        t.putInt("balance", this.balance);
        t.putInt("start", this.start);
        t.putInt("earned", this.earned);
        t.putInt("spent", this.spent);
        t.putIntArray("reasons", this.byReason);
        t.putBoolean("out", this.out);
        t.putInt("out_number", this.outNumber);
        t.putInt("mode", this.mode.getId());
        t.putBoolean("winner", this.winner);
        t.putInt("cash", this.cash);
        t.putLong("away", this.away);
        t.putLong("night", this.night);
        t.putBoolean("watcher", this.watcher);
        return t;
    }

    /** The money that counts for the final ranking. */
    public int total() {
        return this.balance + this.cash;
    }

    /** What cost him the most (null = he never spent). */
    public Reason worst() {
        Reason best = null;
        int most = 0;
        for (Reason r : Reason.values()) {
            if (r.expense && this.byReason[r.ordinal()] > most) {
                most = this.byReason[r.ordinal()];
                best = r;
            }
        }
        return best;
    }
}
