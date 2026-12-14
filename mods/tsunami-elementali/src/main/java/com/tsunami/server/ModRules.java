package com.tsunami.server;

import com.tsunami.Tsunami;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule tsunami:... : the pace of the game and what the waves may do. */
public final class ModRules {
    private ModRules() {
    }

    /** Seconds of calm before every tsunami (to build, buy and get ready). */
    public static final GameRule<Integer> CALM_SECONDS = integer("calm_seconds", 150, 10, 3600);
    /** The tsunamis come by themselves (off: only with /tsunami prossimo or the terminal). */
    public static final GameRule<Boolean> AUTO = bool("auto", true);
    /** Without the upgrades the dome can give way under the pressure. */
    public static final GameRule<Boolean> DOME_BREAKS = bool("dome_breaks", true);
    /** The waves knock the town down and leave the element's marks. */
    public static final GameRule<Boolean> DESTRUCTION = bool("destruction", true);
    /** Percent of elemental monsters after every flood (100 = normal). */
    public static final GameRule<Integer> MONSTERS = integer("monsters", 100, 0, 400);
    /** Percent of life of the bosses (100 = normal). */
    public static final GameRule<Integer> BOSS_HEALTH = integer("boss_health", 100, 10, 1000);

    private static GameRule<Boolean> bool(String name, boolean value) {
        return GameRuleBuilder.forBoolean(value).category(GameRuleCategory.MISC).buildAndRegister(Tsunami.id(name));
    }

    private static GameRule<Integer> integer(String name, int value, int min, int max) {
        return GameRuleBuilder.forInteger(value).range(min, max).category(GameRuleCategory.MISC).buildAndRegister(Tsunami.id(name));
    }

    public static void init() {
    }

    public static boolean on(MinecraftServer server, GameRule<Boolean> rule) {
        return server.getGameRules().get(rule);
    }

    public static int get(MinecraftServer server, GameRule<Integer> rule) {
        return server.getGameRules().get(rule);
    }
}
