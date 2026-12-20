package com.letale.server;

import com.letale.Letale;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** /gamerule letale:... : everything can be tuned or turned off during the live. */
public final class ModRules {
    private ModRules() {
    }

    /** When one player dies everybody starts again (off: deaths are vanilla ones). */
    public static final GameRule<Boolean> SHARED_DEATH = bool("shared_death", true);
    /** Starting again moves everybody to a new part of the world (off: back to the same spawn, the world stays as it is). */
    public static final GameRule<Boolean> NEW_ZONE = bool("new_zone", true);
    /** Hearts at the start of every attempt. */
    public static final GameRule<Integer> BASE_HEARTS = integer("base_hearts", 4, 1, 20);
    /** One more heart every this many levels (0 = never). */
    public static final GameRule<Integer> LEVELS_PER_HEART = integer("levels_per_heart", 5, 0, 50);
    /** The most hearts the levels can give. */
    public static final GameRule<Integer> LEVEL_HEARTS = integer("level_hearts", 6, 0, 20);
    /** The most crafted hearts a player can eat in one attempt. */
    public static final GameRule<Integer> CRAFTED_HEARTS = integer("crafted_hearts", 4, 0, 20);
    /** The icon guide. */
    public static final GameRule<Boolean> GUIDE = bool("guide", true);
    /** Percent of zombie hits that infect. */
    public static final GameRule<Integer> INFECTION_CHANCE = integer("infection_chance", 35, 0, 100);
    /** Seconds the infection takes to kill. */
    public static final GameRule<Integer> INFECTION_SECONDS = integer("infection_seconds", 60, 10, 600);
    /** Percent of farm animals that are rabid. */
    public static final GameRule<Integer> RABID_PERCENT = integer("rabid_percent", 18, 0, 100);
    /** Storms with lightning that hunts the players outdoors. */
    public static final GameRule<Boolean> STORMS = bool("storms", true);
    /** Blood moon nights. */
    public static final GameRule<Boolean> BLOOD_MOON = bool("blood_moon", true);
    /** How big the hole of a nuclear creeper is (blocks of radius). */
    public static final GameRule<Integer> NUKE_RADIUS = integer("nuke_radius", 7, 2, 16);
    /** The first minutes of every attempt are the worst (more splinters, more rabid animals, more lightning). */
    public static final GameRule<Integer> EARLY_MINUTES = integer("early_minutes", 15, 0, 120);
    /** Splinters, leeches, cave-ins, gas, broken legs, food poisoning. */
    public static final GameRule<Boolean> HAZARDS = bool("hazards", true);
    /** The illnesses: cold, diarrhea, hemorrhoids, calluses, lice, chickenpox, hiccups, cramps (leprosy is given on purpose and stays). */
    public static final GameRule<Boolean> ILLNESSES = bool("illnesses", true);

    private static GameRule<Boolean> bool(String name, boolean value) {
        return GameRuleBuilder.forBoolean(value).category(GameRuleCategory.PLAYER).buildAndRegister(Letale.id(name));
    }

    private static GameRule<Integer> integer(String name, int value, int min, int max) {
        return GameRuleBuilder.forInteger(value).range(min, max).category(GameRuleCategory.PLAYER).buildAndRegister(Letale.id(name));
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
