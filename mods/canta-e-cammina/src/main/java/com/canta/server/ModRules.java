package com.canta.server;

import com.canta.Canta;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule canta:... (everything else is in config/canta/canta.json). */
public final class ModRules {
    private ModRules() {
    }

    /** The icon guide to the dragon. */
    public static final GameRule<Boolean> GUIDE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER).buildAndRegister(Canta.id("guide"));

    public static void init() {
    }
}
