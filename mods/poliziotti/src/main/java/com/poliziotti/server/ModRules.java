package com.poliziotti.server;

import com.poliziotti.Poliziotti;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule poliziotti:... */
public final class ModRules {
    private ModRules() {
    }

    /** The crooks commit crimes by themselves (off: only with /polizia crimine). */
    public static final GameRule<Boolean> CRIMES = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MOBS)
            .buildAndRegister(Poliziotti.id("crimes"));
    /** About how many seconds between one crime and the next (it varies a little). */
    public static final GameRule<Integer> CRIME_SECONDS = GameRuleBuilder.forInteger(75).range(10, 3600).category(GameRuleCategory.MOBS)
            .buildAndRegister(Poliziotti.id("crime_seconds"));
    /** At most this many crooks busy at the same time (robbing, running away, fighting). */
    public static final GameRule<Integer> MAX_CRIMINALS = GameRuleBuilder.forInteger(3).range(1, 30).category(GameRuleCategory.MOBS)
            .buildAndRegister(Poliziotti.id("max_criminals"));
    /** Percentage of villagers who are secretly crooks. */
    public static final GameRule<Integer> SUSPECT_PERCENT = GameRuleBuilder.forInteger(40).range(0, 100).category(GameRuleCategory.MOBS)
            .buildAndRegister(Poliziotti.id("suspect_percent"));
    /** When no villager near the cops is a crook any more, a crook comes from outside. */
    public static final GameRule<Boolean> GANGS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MOBS)
            .buildAndRegister(Poliziotti.id("gangs"));

    public static void init() {
    }
}
