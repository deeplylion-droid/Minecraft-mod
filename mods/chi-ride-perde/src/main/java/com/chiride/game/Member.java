package com.chiride.game;

import com.chiride.voice.Severity;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

/** One player who must not laugh, and how it is going. */
public final class Member {
    public final UUID id;
    public String name;
    /** Hearts he has left. */
    public int hearts;
    /** Laughs that counted, laughs the others forgave him. */
    public int laughs;
    public int forgiven;
    /** Whom he accused rightly and wrongly; yellow cards that still count. */
    public int spied;
    public int wrong;
    public int cards;
    /** Seconds of the match without a laugh: the longest. */
    public int calm;
    private long lastLaugh;
    public boolean out;
    /** Ticks of the match when he went out. */
    public long outAt;
    /** The game mode to give back. */
    public String before = "";
    /** Judged more or less strictly than the others (null = like the others). */
    public @Nullable Severity severity;

    public Member(UUID id, String name, int hearts, long now) {
        this.id = id;
        this.name = name;
        this.hearts = hearts;
        this.lastLaugh = now;
    }

    Member(UUID id, CompoundTag t) {
        this.id = id;
        this.name = t.getStringOr("name", "?");
        this.hearts = t.getIntOr("hearts", 10);
        this.laughs = t.getIntOr("laughs", 0);
        this.forgiven = t.getIntOr("forgiven", 0);
        this.spied = t.getIntOr("spied", 0);
        this.wrong = t.getIntOr("wrong", 0);
        this.cards = t.getIntOr("cards", 0);
        this.calm = t.getIntOr("calm", 0);
        this.lastLaugh = t.getLongOr("last_laugh", 0L);
        this.out = t.getBooleanOr("out", false);
        this.outAt = t.getLongOr("out_at", 0L);
        this.before = t.getStringOr("before", "");
        this.severity = Severity.byName(t.getStringOr("severity", ""));
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", this.id.toString());
        t.putString("name", this.name);
        t.putInt("hearts", this.hearts);
        t.putInt("laughs", this.laughs);
        t.putInt("forgiven", this.forgiven);
        t.putInt("spied", this.spied);
        t.putInt("wrong", this.wrong);
        t.putInt("cards", this.cards);
        t.putInt("calm", this.calm);
        t.putLong("last_laugh", this.lastLaugh);
        t.putBoolean("out", this.out);
        t.putLong("out_at", this.outAt);
        t.putString("before", this.before);
        t.putString("severity", this.severity == null ? "" : this.severity.id);
        return t;
    }

    /** He has been serious until {@code now} (ticks of the match). */
    void serious(long now) {
        if (!this.out) {
            this.calm = Math.max(this.calm, (int) ((now - this.lastLaugh) / 20));
        }
    }

    void laughed(long now) {
        this.serious(now);
        this.lastLaugh = now;
    }
}
