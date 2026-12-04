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

    /** Old Tobia: he arrives a minute after the first players, with his board and his missions. */
    public static final GameRule<Boolean> TOBIA = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MISC)
            .buildAndRegister(Naufraghi.id("tobia"));
    /** The tide brings collection shells on the shores and the sea bed every dawn. */
    public static final GameRule<Boolean> SHELLS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MISC)
            .buildAndRegister(Naufraghi.id("shells"));
    /** A ship passes on the horizon every this many days (0 = never). */
    public static final GameRule<Integer> SHIP_DAYS = GameRuleBuilder.forInteger(3).range(0, 100).category(GameRuleCategory.MISC)
            .buildAndRegister(Naufraghi.id("ship_days"));
    /** No ship before this day. */
    public static final GameRule<Integer> SHIP_FIRST_DAY = GameRuleBuilder.forInteger(5).range(1, 1000).category(GameRuleCategory.MISC)
            .buildAndRegister(Naufraghi.id("ship_first_day"));
    /** The old whale passes off the shore every this many days (0 = never). */
    public static final GameRule<Integer> WHALE_DAYS = GameRuleBuilder.forInteger(2).range(0, 100).category(GameRuleCategory.MISC)
            .buildAndRegister(Naufraghi.id("whale_days"));
    /** A turtle nest hatches on the beach every this many days (0 = never: off until the evening has been played for real). */
    public static final GameRule<Integer> TURTLE_DAYS = GameRuleBuilder.forInteger(0).range(0, 100).category(GameRuleCategory.MISC)
            .buildAndRegister(Naufraghi.id("turtle_days"));
    /** A tropical storm about every this many days (0 = never). */
    public static final GameRule<Integer> STORM_DAYS = GameRuleBuilder.forInteger(4).range(0, 100).category(GameRuleCategory.MISC)
            .buildAndRegister(Naufraghi.id("storm_days"));
    /** Where a player dies a driftwood cross keeps their things. */
    public static final GameRule<Boolean> GRAVES = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Naufraghi.id("graves"));
    /** Monkeys in the palm groves (they steal and throw coconuts). */
    public static final GameRule<Boolean> MONKEYS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.SPAWNING)
            .buildAndRegister(Naufraghi.id("monkeys"));
    /** The shipwreck scene the first time a player enters the world. */
    public static final GameRule<Boolean> INTRO = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.PLAYER)
            .buildAndRegister(Naufraghi.id("intro"));

    public static void init() {
    }
}
