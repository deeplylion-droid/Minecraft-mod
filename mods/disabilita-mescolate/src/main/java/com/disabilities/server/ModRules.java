package com.disabilities.server;

import com.disabilities.Disabilities;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/**
 * /gamerule disabilities:unique, disabilities:reroll_on_death, disabilities:episodes,
 * disabilities:min_picks, disabilities:max_picks, disabilities:shuffle_seconds.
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
     * Disabilità Mescolate: seconds between two shuffles (default 180 = 3 minutes, as the user asked;
     * 0 = never; less than {@link Shuffler#MIN_SECONDS} counts as that).
     */
    public static final GameRule<Integer> SHUFFLE_SECONDS = GameRuleBuilder.forInteger(Shuffler.DEFAULT_SECONDS)
            .range(0, 3600).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Disabilities.id("shuffle_seconds"));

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
