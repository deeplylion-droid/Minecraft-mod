package com.soldi.server;

import com.soldi.Soldi;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule soldi:... (everything about money is in the price list instead). */
public final class ModRules {
    private ModRules() {
    }

    /** The icon guide to the dragon. */
    public static final GameRule<Boolean> GUIDE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER).buildAndRegister(Soldi.id("guide"));

    public static void init() {
    }
}
