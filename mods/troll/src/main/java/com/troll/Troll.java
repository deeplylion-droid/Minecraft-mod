package com.troll;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.troll.guide.Guide;
import com.troll.entity.ModEntities;
import com.troll.creature.Creatures;
import com.troll.creature.CreatureFile;
import com.troll.command.ChunkCommand;
import com.troll.arena.ArenaFile;
import com.troll.arena.Arena;
import com.troll.command.TrollCommand;
import com.troll.config.TrollConfig;
import com.troll.data.ModData;
import com.troll.item.ModItems;
import com.troll.net.Net;
import com.troll.server.Joining;
import com.troll.server.Kings;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Troll: one player becomes the Glitch King (name, colours and powers in config/troll/troll.json) and
 * plays tricks on his friends from a wheel; the others craft an antivirus. Or he becomes a creature
 * that starts as a cub and grows by eating (config/troll/creatura.json). The one-chunk arena
 * (config/troll/arena.json) works with both, or by itself.
 */
public class Troll implements ModInitializer {
    public static final String MOD_ID = "troll";
    public static final Logger LOGGER = LoggerFactory.getLogger("Troll");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModItems.init();
        ModData.init();
        Net.init();
        Kings.init();
        Joining.init();
        ModEntities.init();
        Creatures.init();
        Arena.init();
        Guide.init();
        TrollCommand.init();
        ChunkCommand.init();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            TrollConfig.load();
            CreatureFile.load();
            ArenaFile.load();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Creatures.tick(server);
            Arena.tick(server);
        });
    }
}
