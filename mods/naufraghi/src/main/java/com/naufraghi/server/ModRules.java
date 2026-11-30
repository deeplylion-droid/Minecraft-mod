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

    /** Sunburn: off, the sun never burns. */
    public static final GameRule<Boolean> SUNBURN = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Naufraghi.id("sunburn"));
    /** Minutes in the midday sun, with nothing on, before sunstroke (with clothes and oil it takes much longer). */
    public static final GameRule<Integer> SUNBURN_MINUTES = GameRuleBuilder.forInteger(10).range(1, 600).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Naufraghi.id("sunburn_minutes"));
    /** Minutes in the shade to cool down completely (water and aloe are quicker). */
    public static final GameRule<Integer> SUNBURN_RECOVERY_MINUTES = GameRuleBuilder.forInteger(5).range(1, 600).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Naufraghi.id("sunburn_recovery_minutes"));
    /** Sunstroke hurts (down to one heart on easy and normal, like starving; it can kill on hard). */
    public static final GameRule<Boolean> SUNBURN_DAMAGE = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Naufraghi.id("sunburn_damage"));

    /** The anaconda: one lies in wait near the shore around the players. */
    public static final GameRule<Boolean> ANACONDAS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.SPAWNING)
            .buildAndRegister(Naufraghi.id("anacondas"));
    /** Seconds it takes the anaconda to digest a player with full health (if nobody saves them). */
    public static final GameRule<Integer> ANACONDA_DIGEST_SECONDS = GameRuleBuilder.forInteger(30).range(5, 3600).category(GameRuleCategory.MOBS)
            .buildAndRegister(Naufraghi.id("anaconda_digest_seconds"));
    /** Damage the others must deal to the anaconda (while it holds or digests someone) to make it let go. */
    public static final GameRule<Integer> ANACONDA_RESCUE_DAMAGE = GameRuleBuilder.forInteger(16).range(1, 500).category(GameRuleCategory.MOBS)
            .buildAndRegister(Naufraghi.id("anaconda_rescue_damage"));

    /** Seagulls steal food from hands and from the ground. */
    public static final GameRule<Boolean> SEAGULL_THIEVES = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MOBS)
            .buildAndRegister(Naufraghi.id("seagull_thieves"));

    /** Glowing, stinging jellyfish in the sea at night. */
    public static final GameRule<Boolean> JELLYFISH = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.SPAWNING)
            .buildAndRegister(Naufraghi.id("jellyfish"));

    public static void init() {
    }
}
