package com.ondate;

import com.ondate.abyss.Abyss;
import com.ondate.block.ModBlocks;
import com.ondate.data.ModData;
import com.ondate.entity.ModEntities;
import com.ondate.game.Game;
import com.ondate.item.ModItems;
import com.ondate.net.Net;
import com.ondate.scenario.Scenarios;
import com.ondate.server.Joining;
import com.ondate.server.OndateCommand;
import com.ondate.server.Remote;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ondate: the director's remote for "build a bunker, then survive the waves" videos. A countdown to build,
 * then waves of mobs described in a file (any mob by id, also from other mods: the dinosaurs of Ancient Creature)
 * that come from the chosen side, walk to the centre of the bunker and break the weak blocks in the way,
 * a pause between the waves to repair, and at the end a boss: a mob of your choice, made huge. You win if at
 * least one player is still alive when the boss falls.
 */
public class Ondate implements ModInitializer {
    public static final String MOD_ID = "ondate";
    public static final Logger LOG = LoggerFactory.getLogger("Ondate");
    /** More lines in the log, for the tests: a file {@code ondate.debug} in the game folder, or {@code -Dondate.debug=true}. */
    public static final boolean DEBUG = Boolean.getBoolean("ondate.debug") || java.nio.file.Files.exists(java.nio.file.Path.of("ondate.debug"));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModEntities.init();
        ModBlocks.init();
        ModItems.init();
        ModData.init();
        Net.init();
        Scenarios.init();
        Game.init();
        Abyss.init();
        Remote.init();
        com.ondate.server.Keeper.init();
        Joining.init();
        OndateCommand.init();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> Scenarios.reload(server, null));
        LOG.info("Ondate: preparate il bunker");
    }
}
