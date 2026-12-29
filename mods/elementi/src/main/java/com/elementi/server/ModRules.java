package com.elementi.server;

import com.elementi.Elementi;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule elementi:... (everything else is in config/elementi/elementi.json). */
public final class ModRules {
    private ModRules() {
    }

    /** The icon guide to the dragon. */
    public static final GameRule<Boolean> GUIDE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER).buildAndRegister(Elementi.id("guide"));

    public static void init() {
    }
}
