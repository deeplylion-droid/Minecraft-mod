package com.prigioni.server;

import com.prigioni.Prigioni;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule prigioni:... */
public final class ModRules {
    private ModRules() {
    }

    /** All prices and incomes, in percent (100 = the table of the README). */
    public static final GameRule<Integer> MONEY_PERCENT = GameRuleBuilder.forInteger(100).range(1, 100000).category(GameRuleCategory.MISC)
            .buildAndRegister(Prigioni.id("money_percent"));
    /** The level the poor prison starts at, and the rich one. */
    public static final GameRule<Integer> START_POOR = GameRuleBuilder.forInteger(1).range(1, 6).category(GameRuleCategory.MISC)
            .buildAndRegister(Prigioni.id("start_poor"));
    public static final GameRule<Integer> START_RICH = GameRuleBuilder.forInteger(5).range(1, 6).category(GameRuleCategory.MISC)
            .buildAndRegister(Prigioni.id("start_rich"));
    /** The money in the rich prison's safe at the start (the poor one starts with nothing). */
    public static final GameRule<Integer> START_RICH_CASH = GameRuleBuilder.forInteger(250000).range(0, 100000000).category(GameRuleCategory.MISC)
            .buildAndRegister(Prigioni.id("start_rich_cash"));
    /** How long a prisoner stays (seconds); then the cell is free again. */
    public static final GameRule<Integer> SENTENCE_SECONDS = GameRuleBuilder.forInteger(150).range(20, 36000).category(GameRuleCategory.MOBS)
            .buildAndRegister(Prigioni.id("sentence_seconds"));
    /** Seconds between two meals (the bell, the food taken from the canteen). */
    public static final GameRule<Integer> MEAL_SECONDS = GameRuleBuilder.forInteger(180).range(30, 36000).category(GameRuleCategory.MOBS)
            .buildAndRegister(Prigioni.id("meal_seconds"));
    /** The prisoners try to escape by themselves. */
    public static final GameRule<Boolean> ESCAPES = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MOBS)
            .buildAndRegister(Prigioni.id("escapes"));
    /** The prisoners riot when they are too angry. */
    public static final GameRule<Boolean> RIOTS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MOBS)
            .buildAndRegister(Prigioni.id("riots"));
    /** Now and then a dangerous criminal asks to be locked up (big money, big trouble). */
    public static final GameRule<Boolean> BOSS_OFFERS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MOBS)
            .buildAndRegister(Prigioni.id("boss_offers"));
    /** Minutes between two offers of a dangerous criminal (for each prison). */
    public static final GameRule<Integer> BOSS_MINUTES = GameRuleBuilder.forInteger(8).range(1, 600).category(GameRuleCategory.MOBS)
            .buildAndRegister(Prigioni.id("boss_minutes"));
    /** Blocks of the prisons cannot be broken by hand except by their own directors. */
    public static final GameRule<Boolean> PROTECT = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Prigioni.id("protect"));

    public static void init() {
    }
}
