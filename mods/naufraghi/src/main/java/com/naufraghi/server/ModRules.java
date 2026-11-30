package com.naufraghi.server;

import com.naufraghi.Naufraghi;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule naufraghi:... */
public final class ModRules {
    private ModRules() {
    }

    /** The shark: there is always one around the players at sea. */
    public static final GameRule<Boolean> SHARKS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.SPAWNING)
            .buildAndRegister(Naufraghi.id("sharks"));
    /** Thirst: off, nobody needs to drink. */
    public static final GameRule<Boolean> THIRST = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Naufraghi.id("thirst"));
    /** Things drift by on the sea (planks, barrels, crates...). */
    public static final GameRule<Boolean> DEBRIS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.SPAWNING)
            .buildAndRegister(Naufraghi.id("debris"));

    public static void init() {
    }
}
