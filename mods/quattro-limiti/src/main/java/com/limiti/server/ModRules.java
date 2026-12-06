package com.limiti.server;

import com.limiti.Limiti;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

public final class ModRules {
    private ModRules() {
    }

    /** Nobody can pick a limit someone else has, until all four are taken. */
    public static final GameRule<Boolean> UNIQUE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Limiti.id("unique"));
    /** The guide (icons at the top, compass, beam). */
    public static final GameRule<Boolean> GUIDE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Limiti.id("guide"));

    public static void init() {
    }
}
