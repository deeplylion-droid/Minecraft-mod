package com.troll;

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
 * plays tricks on his friends from a wheel; the others craft an antivirus.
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
        TrollCommand.init();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> TrollConfig.load());
    }
}
