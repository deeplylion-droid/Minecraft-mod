package com.disabilities.server;

import com.disabilities.Disabilities;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/**
 * /gamerule disabilities:unique, disabilities:reroll_on_death, disabilities:episodes,
 * disabilities:min_picks, disabilities:max_picks, disabilities:random, disabilities:per_player,
 * disabilities:reroll_minutes.
 */
public final class ModRules {
    private ModRules() {
    }

    /**
     * Two players cannot have the same condition (default on). When the free ones are not enough
     * for a player any more, that player may take the others' too.
     */
    public static final GameRule<Boolean> UNIQUE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("unique"));
    /** When you die you choose again (default off). */
    public static final GameRule<Boolean> REROLL_ON_DEATH = GameRuleBuilder.forBoolean(false).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("reroll_on_death"));
    /** Random episodes (sleep attacks, tics, sneezes, stumbles...): turn off to pause them. */
    public static final GameRule<Boolean> EPISODES = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("episodes"));

    /** How many conditions every player must pick at least (default 2). */
    public static final GameRule<Integer> MIN_PICKS = GameRuleBuilder.forInteger(com.disabilities.condition.Condition.DEFAULT_MIN)
            .range(1, com.disabilities.condition.Condition.MOST).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("min_picks"));
    /** How many conditions every player may pick at most (default 4). */
    public static final GameRule<Integer> MAX_PICKS = GameRuleBuilder.forInteger(com.disabilities.condition.Condition.DEFAULT_MAX)
            .range(1, com.disabilities.condition.Condition.MOST).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("max_picks"));

    /**
     * 1.2.0: nobody chooses, everybody gets {@link #PER_PLAYER} random conditions (default on). Off =
     * the chooser of 1.1, with min_picks and max_picks.
     */
    public static final GameRule<Boolean> RANDOM = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("random"));
    /** How many random conditions everybody gets (default 3). */
    public static final GameRule<Integer> PER_PLAYER = GameRuleBuilder.forInteger(com.disabilities.condition.Condition.DEFAULT_PER_PLAYER)
            .range(1, com.disabilities.condition.Condition.MOST).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("per_player"));
    /** Every this many minutes everybody's conditions are replaced by new random ones (default 10, 0 = never). */
    public static final GameRule<Integer> REROLL_MINUTES = GameRuleBuilder.forInteger(Reroll.DEFAULT_MINUTES)
            .range(0, 1440).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("reroll_minutes"));

    /** The icon guide to the dragon, while everybody has every disability (1.3.0). */
    public static final GameRule<Boolean> GUIDE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("guide"));

    public static void init() {
    }

    /** The smallest number of conditions to pick, from the rules. */
    public static int minPicks(net.minecraft.server.MinecraftServer server) {
        return Math.clamp(server.getGameRules().get(MIN_PICKS), 1, com.disabilities.condition.Condition.MOST);
    }

    /** The largest number of conditions to pick, from the rules (never less than the smallest). */
    public static int maxPicks(net.minecraft.server.MinecraftServer server) {
        return Math.max(minPicks(server), Math.clamp(server.getGameRules().get(MAX_PICKS), 1, com.disabilities.condition.Condition.MOST));
    }
}
