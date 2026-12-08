package com.limiti;

import com.limiti.guide.Guide;
import com.limiti.item.ModItems;
import com.limiti.limit.ModData;
import com.limiti.net.Net;
import com.limiti.server.Chooser;
import com.limiti.server.Gestures;
import com.limiti.server.Hands;
import com.limiti.server.LimitiCommand;
import com.limiti.server.ModRules;
import com.limiti.server.Speech;
import com.limiti.sound.ModSounds;
import com.limiti.world.Challenge;
import com.limiti.world.WardenWorld;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Quattro Limiti: on your first spawn you pick one limit (you cannot see, hear, speak, or your hands
 * are tied) and the group has to beat the Ender Dragon anyway. A guide made only of icons shows the
 * next step, and the "Fino al Drago" world puts everything you need close together.
 */
public class Limiti implements ModInitializer {
    public static final String MODID = "limiti";
    public static final Logger LOGGER = LoggerFactory.getLogger("Quattro Limiti");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    @Override
    public void onInitialize() {
        ModData.init();
        ModSounds.init();
        ModItems.init();
        ModRules.init();
        Net.init();
        Chooser.init();
        Hands.init();
        Speech.init();
        Gestures.init();
        Guide.init();
        Challenge.init();
        WardenWorld.init();
        LimitiCommand.init();
    }
}
