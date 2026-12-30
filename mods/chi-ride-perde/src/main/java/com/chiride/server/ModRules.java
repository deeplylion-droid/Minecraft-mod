package com.chiride.server;

import com.chiride.ChiRide;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule chiride:... (everything else is in config/chiride/chiride.json). */
public final class ModRules {
    private ModRules() {
    }

    /** The icon guide to the dragon. */
    public static final GameRule<Boolean> GUIDE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER).buildAndRegister(ChiRide.id("guide"));

    public static void init() {
    }
}
