package com.prigioni.prison;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/**
 * The levels of a prison. {@code income}: what a prisoner pays when locked in a cell; {@code upgrade}: the cost
 * of the next level (0 = the last). Money is multiplied by the gamerule {@code prigioni:money_percent}.
 */
public enum Tier {
    RUINS(0, "rovine", null, 0, 0L, 0L),
    SHACK(1, "baracca", "tier1", 3, 150L, 1_000L),
    WILD_WEST(2, "far_west", "tier2", 8, 600L, 5_000L),
    FORTRESS(3, "fortezza", "tier3", 20, 3_000L, 40_000L),
    ELITE(4, "elite", "tier4", 24, 12_000L, 150_000L),
    DIAMOND(5, "diamante", "tier5", 28, 40_000L, 1_000_000L),
    PYRAMID(6, "piramide", "tier6", 28, 100_000L, 0L);

    public static final Tier[] ALL = values();
    /** What a super criminal pays (level 6 only). */
    public static final long SUPER_INCOME = 500_000L;

    public final int level;
    private final String id;
    /** The template and layout name (null: the ruins are made by code). */
    public final @Nullable String template;
    /** Cells it is meant to have (the layout file has the real list). */
    public final int cells;
    public final long income;
    public final long upgrade;

    Tier(int level, String id, @Nullable String template, int cells, long income, long upgrade) {
        this.level = level;
        this.id = id;
        this.template = template;
        this.cells = cells;
        this.income = income;
        this.upgrade = upgrade;
    }

    public String id() {
        return this.id;
    }

    public MutableComponent title() {
        return Component.translatable("prigioni.tier." + this.id);
    }

    /** For banners: the client translates it. */
    public String key() {
        return "@prigioni.tier." + this.id;
    }

    public @Nullable Tier next() {
        return this.level + 1 < ALL.length ? ALL[this.level + 1] : null;
    }

    public static Tier of(int level) {
        return ALL[Math.max(0, Math.min(ALL.length - 1, level))];
    }

    public static @Nullable Tier byId(String id) {
        for (Tier t : ALL) {
            if (t.id.equals(id) || String.valueOf(t.level).equals(id)) {
                return t;
            }
        }
        return null;
    }
}
