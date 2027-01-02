package com.ascensore;

import com.ascensore.config.Settings;
import com.ascensore.data.ModData;
import com.ascensore.game.Run;
import com.ascensore.net.Net;
import com.ascensore.people.Kind;
import com.ascensore.people.Skins;
import com.ascensore.server.AscensoreCommand;
import com.ascensore.server.Joining;
import com.ascensore.server.Protection;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ultimo Ascensore: fifty floors to go down, and not everybody who wants to get in is a person. */
public class Ascensore implements ModInitializer {
    public static final String ID = "ascensore";
    public static final Logger LOG = LoggerFactory.getLogger("Ultimo Ascensore");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModBlocks.init();
        ModEntities.init();
        ModData.init();
        Net.init();
        Settings.init();
        Kind.init();
        Skins.init();
        Run.init();
        com.ascensore.game.Show.init();
        Joining.init();
        Protection.init();
        AscensoreCommand.init();
    }
}
