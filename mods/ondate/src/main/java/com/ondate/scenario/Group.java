package com.ondate.scenario;

import org.jspecify.annotations.Nullable;

/**
 * A group of a wave: {@code count} mobs of one kind, {@code batch} at a time every {@code every} seconds
 * (after {@code delay} seconds from the start of the wave), from {@code side}.
 *
 * @param mob      the mob's id ({@code minecraft:zombie}, {@code ancientcreature:ancient_creature}...)
 * @param fallback the id used when {@code mob} is not installed (null = the group is skipped)
 * @param health   multiplier of the mob's life
 * @param damage   multiplier of its damage
 * @param speed    multiplier of its speed
 * @param scale    size (the {@code minecraft:scale} attribute, 1 = normal)
 * @param attack   damage of a blow for the mobs that have no attack of their own (before {@code damage})
 * @param flying   true: comes from the sky; null = decided from the mob
 * @param height   how high above the ground the flying ones appear
 * @param breakSpeed how fast it breaks the weak blocks (1 = normal, 0 = never)
 * @param heavy    true: the ground shakes under its steps; null = decided from its size
 * @param perPlayer how many more for every player beyond the scenario's base number (0.5 = one more every two players)
 */
public record Group(String mob, @Nullable String fallback, int count, Side side, float every, int batch, float delay,
                    float health, float damage, float speed, float scale, float attack, @Nullable Boolean flying, float height,
                    boolean baby, @Nullable String nbt, @Nullable String name, float breakSpeed, @Nullable Boolean heavy, float perPlayer) {

    /** How many come with {@code extra} players beyond the base number (at least 1, at most 500). */
    public int count(int extra) {
        int n = Math.round(this.count + this.perPlayer * Math.max(0, extra));
        return Math.max(1, Math.min(500, n));
    }

    /** How many of the group should be out after these ticks of the wave, of {@code total}. */
    public int dueAfter(long ticks, int total) {
        float t = ticks / 20.0F - this.delay;
        if (t < 0.0F) {
            return 0;
        }
        int spawns = this.every <= 0.0F ? Integer.MAX_VALUE : (int) Math.floor(t / this.every) + 1;
        long due = (long) spawns * this.batch;
        return (int) Math.min(total, due);
    }
}
