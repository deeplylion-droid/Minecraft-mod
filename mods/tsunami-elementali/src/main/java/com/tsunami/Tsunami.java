package com.tsunami;

import com.tsunami.block.ModBlocks;
import com.tsunami.bunker.Elevator;
import com.tsunami.bunker.RoomTemplates;
import com.tsunami.bunker.Shop;
import com.tsunami.data.ModData;
import com.tsunami.entity.ModEntities;
import com.tsunami.game.Game;
import com.tsunami.game.Siren;
import com.tsunami.item.ModItems;
import com.tsunami.net.Net;
import com.tsunami.power.Powers;
import com.tsunami.power.Zones;
import com.tsunami.server.Joining;
import com.tsunami.server.ModRules;
import com.tsunami.server.TsunamiCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tsunami Elementali: a bunker under a glass dome, and five tsunamis one after the other (water, lava,
 * acid, nature, void). Every tsunami is raised by a giant titan on the horizon, floods the land over the
 * dome and leaves elemental monsters and a boss behind; their essences buy the bunker's next rooms, the
 * gauntlet's powers and the weapons for the next element. If the dome gives way, down with the elevator.
 */
public class Tsunami implements ModInitializer {
    public static final String MOD_ID = "tsunami";
    public static final Logger LOG = LoggerFactory.getLogger("Tsunami Elementali");
    /** More lines in the log, for the tests: a file {@code tsunami.debug} in the game folder, or {@code -Dtsunami.debug=true}. */
    public static final boolean DEBUG = Boolean.getBoolean("tsunami.debug") || java.nio.file.Files.exists(java.nio.file.Path.of("tsunami.debug"));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModRules.init();
        ModSounds.init();
        ModParticles.init();
        com.tsunami.effect.ModEffects.init();
        ModBlocks.init();
        ModEntities.init();
        ModItems.init();
        ModData.init();
        Net.init();
        Joining.init();
        Game.init();
        Siren.init();
        Zones.init();
        com.tsunami.power.Gild.init();
        com.tsunami.bunker.Boosts.init();
        Powers.init();
        Elevator.init();
        Shop.init();
        TsunamiCommand.init();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            RoomTemplates.clear();
            Zones.clear();
            com.tsunami.power.Gild.clear();
        });
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, ok) -> RoomTemplates.clear());
        LOG.info("Tsunami Elementali: arriva l'onda");
    }
}
