package com.vincoli.server;

import com.vincoli.Vincoli;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule vincoli:... (everything else is in config/vincoli/vincoli.json). */
public final class ModRules {
    private ModRules() {
    }

    /** The icon guide to the dragon. */
    public static final GameRule<Boolean> GUIDE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER).buildAndRegister(Vincoli.id("guide"));

    public static void init() {
    }
}
