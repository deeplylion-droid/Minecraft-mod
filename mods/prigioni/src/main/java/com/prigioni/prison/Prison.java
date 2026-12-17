package com.prigioni.prison;

import com.prigioni.data.Side;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.jspecify.annotations.Nullable;

/** One of the two prisons: its level, its money, who is in which cell and what is happening in it. */
public final class Prison {
    public final Side side;
    public int tier;
    public long cash;
    /** Money earned in all (for the end titles and the HUD). */
    public long earned;
    public int arrivals;
    public int escapes;
    public int caught;
    public int riots;
    /** The anger of the prisoners, 0..100: at 100 they riot. */
    public float anger;
    public boolean rioting;
    public long riotStart;
    /** The escape alarm sounds until this game time. */
    public long alarmUntil;
    /** The level being built (-1 = none) and when the building started. */
    public int buildTo = -1;
    public long buildStart;
    /** Who sits in each cell of the current level (null = free): NPC or player. */
    public final List<@Nullable UUID> cells = new ArrayList<>();
    public final List<@Nullable UUID> supers = new ArrayList<>();
    /** The dangerous criminal held in this prison (null = none). */
    public @Nullable UUID boss;
    /** A bandit raid in course (until this game time, 0 = none) and how many waves are left. */
    public long raidUntil;
    public int raidWaves;
    public long lastMeal;
    /** The last meal found the canteen empty. */
    public boolean hungry;
    /** The bus (or the plane) on its way for this prison: what it brings and when it was called. */
    public int busCount;
    public boolean busSupers;
    public long busCalled;
    /** The next offer of a dangerous criminal (game time). */
    public long nextBossOffer;
    /** The prisons ruined by the bomb: since when (0 = never). */
    public long ruinedAt;

    public Prison(Side side) {
        this.side = side;
    }

    public Tier tierEnum() {
        return Tier.of(this.tier);
    }

    public boolean building() {
        return this.buildTo >= 0;
    }

    public int occupied() {
        int n = 0;
        for (UUID u : this.cells) {
            if (u != null) {
                n++;
            }
        }
        return n;
    }

    public int occupiedSupers() {
        int n = 0;
        for (UUID u : this.supers) {
            if (u != null) {
                n++;
            }
        }
        return n;
    }

    public int freeCells() {
        return this.cells.size() - this.occupied();
    }

    /** The index of the cell that holds {@code who}, or -1. */
    public int cellOf(UUID who) {
        return this.cells.indexOf(who);
    }

    public int superOf(UUID who) {
        return this.supers.indexOf(who);
    }

    /** Makes the cell list as long as the level's (the people in the cells that disappear are returned). */
    public List<UUID> resize(int n, int superN) {
        List<UUID> out = new ArrayList<>();
        while (this.cells.size() > n) {
            UUID u = this.cells.remove(this.cells.size() - 1);
            if (u != null) {
                out.add(u);
            }
        }
        while (this.cells.size() < n) {
            this.cells.add(null);
        }
        while (this.supers.size() > superN) {
            UUID u = this.supers.remove(this.supers.size() - 1);
            if (u != null) {
                out.add(u);
            }
        }
        while (this.supers.size() < superN) {
            this.supers.add(null);
        }
        return out;
    }

    public void free(UUID who) {
        int i = this.cells.indexOf(who);
        if (i >= 0) {
            this.cells.set(i, null);
        }
        int s = this.supers.indexOf(who);
        if (s >= 0) {
            this.supers.set(s, null);
        }
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("tier", this.tier);
        t.putLong("cash", this.cash);
        t.putLong("earned", this.earned);
        t.putInt("arrivals", this.arrivals);
        t.putInt("escapes", this.escapes);
        t.putInt("caught", this.caught);
        t.putInt("riots", this.riots);
        t.putFloat("anger", this.anger);
        t.putBoolean("rioting", this.rioting);
        t.putLong("riot_start", this.riotStart);
        t.putLong("alarm_until", this.alarmUntil);
        t.putInt("build_to", this.buildTo);
        t.putLong("build_start", this.buildStart);
        t.put("cells", uuids(this.cells));
        t.put("supers", uuids(this.supers));
        if (this.boss != null) {
            t.putString("boss", this.boss.toString());
        }
        t.putLong("raid_until", this.raidUntil);
        t.putInt("raid_waves", this.raidWaves);
        t.putLong("last_meal", this.lastMeal);
        t.putBoolean("hungry", this.hungry);
        t.putLong("next_boss", this.nextBossOffer);
        t.putLong("ruined_at", this.ruinedAt);
        return t;
    }

    void load(CompoundTag t) {
        this.tier = t.getIntOr("tier", this.tier);
        this.cash = t.getLongOr("cash", 0L);
        this.earned = t.getLongOr("earned", 0L);
        this.arrivals = t.getIntOr("arrivals", 0);
        this.escapes = t.getIntOr("escapes", 0);
        this.caught = t.getIntOr("caught", 0);
        this.riots = t.getIntOr("riots", 0);
        this.anger = t.getFloatOr("anger", 0.0F);
        this.rioting = t.getBooleanOr("rioting", false);
        this.riotStart = t.getLongOr("riot_start", 0L);
        this.alarmUntil = t.getLongOr("alarm_until", 0L);
        this.buildTo = t.getIntOr("build_to", -1);
        this.buildStart = t.getLongOr("build_start", 0L);
        read(t.getListOrEmpty("cells"), this.cells);
        read(t.getListOrEmpty("supers"), this.supers);
        this.boss = parse(t.getStringOr("boss", ""));
        this.raidUntil = t.getLongOr("raid_until", 0L);
        this.raidWaves = t.getIntOr("raid_waves", 0);
        this.lastMeal = t.getLongOr("last_meal", 0L);
        this.hungry = t.getBooleanOr("hungry", false);
        this.nextBossOffer = t.getLongOr("next_boss", 0L);
        this.ruinedAt = t.getLongOr("ruined_at", 0L);
    }

    private static ListTag uuids(List<@Nullable UUID> list) {
        ListTag out = new ListTag();
        for (UUID u : list) {
            out.add(StringTag.valueOf(u == null ? "" : u.toString()));
        }
        return out;
    }

    private static void read(ListTag in, List<@Nullable UUID> out) {
        out.clear();
        for (Tag e : in) {
            out.add(parse(e.asString().orElse("")));
        }
    }

    static @Nullable UUID parse(String s) {
        if (s.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
