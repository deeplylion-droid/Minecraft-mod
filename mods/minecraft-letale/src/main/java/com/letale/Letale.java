package com.letale;

import com.letale.data.ModData;
import com.letale.effect.ModEffects;
import com.letale.entity.ModEntities;
import com.letale.guide.Guide;
import com.letale.hazard.BloodMoon;
import com.letale.hazard.Falls;
import com.letale.hazard.Food;
import com.letale.hazard.Leeches;
import com.letale.hazard.Mines;
import com.letale.hazard.Splinters;
import com.letale.hazard.Storms;
import com.letale.item.ModItems;
import com.letale.mob.Mobs;
import com.letale.net.Net;
import com.letale.run.Hearts;
import com.letale.run.Runs;
import com.letale.server.Joining;
import com.letale.server.LetaleCommand;
import com.letale.server.ModRules;
import com.letale.world.FastWorld;
import com.letale.world.WorldCommand;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Minecraft Letale: a very hard Minecraft for a long live stream. When one player dies, everybody
 * starts again: a cinematic, then the eyes open in a new part of the world with empty hands. The
 * players have few hearts (more with the levels, or crafted), and everything wants them dead: nuclear
 * creepers, sniper skeletons, zombies that infect, splinters from the trees, lightning, leeches in the
 * water, cave-ins, gas, rabid farm animals with red eyes... The goal is the Ender Dragon, with the icon
 * guide and the fast world of the vanilla challenges.
 */
public class Letale implements ModInitializer {
    public static final String MOD_ID = "letale";
    public static final Logger LOG = LoggerFactory.getLogger("Minecraft Letale");
    /** More lines in the log, for the tests: the file {@code letale.debug} in the server folder, or {@code -Dletale.debug=true}. */
    public static final boolean DEBUG = Boolean.getBoolean("letale.debug") || new java.io.File("letale.debug").exists();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModData.init();
        ModRules.init();
        ModSounds.init();
        ModParticles.init();
        ModEffects.init();
        ModEntities.init();
        ModItems.init();
        Net.init();
        Joining.init();
        Runs.init();
        Hearts.init();
        Guide.init();
        FastWorld.init();
        Mobs.init();
        com.letale.mob.Nuke.init();
        com.letale.util.TempBlocks.init();
        com.letale.hazard.Afflictions.init();
        Splinters.init();
        Storms.init();
        Leeches.init();
        Mines.init();
        Falls.init();
        Food.init();
        BloodMoon.init();
        com.letale.illness.Illnesses.init();
        com.letale.leprosy.Leprosy.init();
        LetaleCommand.init();
        WorldCommand.init();
        LOG.info("Minecraft Letale: buona fortuna");
    }
}
