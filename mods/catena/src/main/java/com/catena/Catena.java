package com.catena;

import com.catena.chain.SharedDeath;
import com.catena.chain.Tether;
import com.catena.config.Settings;
import com.catena.data.ModData;
import com.catena.entity.ModEntities;
import com.catena.game.Match;
import com.catena.guide.Guide;
import com.catena.item.ModItems;
import com.catena.net.Net;
import com.catena.server.CatenaCommand;
import com.catena.server.Joining;
import com.catena.world.FastWorld;
import com.catena.world.WorldCommand;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Catena: the players are chained in couples, die together, and the first couple to kill the dragon wins. */
public class Catena implements ModInitializer {
    public static final String ID = "catena";
    public static final Logger LOG = LoggerFactory.getLogger("Catena");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModEntities.init();
        ModItems.init();
        ModData.init();
        Net.init();
        Settings.init();
        Match.init();
        Tether.init();
        SharedDeath.init();
        Joining.init();
        Guide.init();
        FastWorld.init();
        WorldCommand.init();
        CatenaCommand.init();
    }
}
