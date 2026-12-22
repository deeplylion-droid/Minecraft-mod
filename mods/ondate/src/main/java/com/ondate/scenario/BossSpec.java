package com.ondate.scenario;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The final boss: a mob made bigger with {@code minecraft:scale}, with its own life, damage and name, and
 * maybe an escort.
 *
 * @param health          its life (max 1024, the limit of Minecraft's attribute)
 * @param healthPerPlayer life added for every player beyond the scenario's base number
 * @param damage          the damage of its blows
 * @param speed           multiplier of its speed
 * @param bar             colour of the boss bar ({@code rosso}, {@code viola}, {@code verde}...)
 * @param armor           armour points (null = its own)
 * @param knockback       resistance to being pushed, 0-1 (null = 0.85 more than its own)
 * @param pauseBefore     the pause before it (seconds, -1 = the last wave's pause)
 * @param time            the time of day it brings (null = unchanged)
 */
public record BossSpec(String mob, @Nullable String fallback, String name, float scale, float health, float healthPerPlayer, float damage,
                       float speed, Side side, @Nullable String nbt, List<Group> escort, String bar, Wave.Alarm alarm, @Nullable Float armor,
                       @Nullable Float knockback, int pauseBefore, @Nullable Long time) {

    /**
     * The life of the boss with {@code extra} players beyond the base number. Minecraft's limit is 1024: above it
     * the boss gets 1024 and takes proportionally less damage (see {@code ModData.Raid#toughness}).
     */
    public float healthFor(int extra) {
        return this.health + this.healthPerPlayer * Math.max(0, extra);
    }
}
