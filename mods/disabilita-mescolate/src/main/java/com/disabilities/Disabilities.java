package com.disabilities;

import com.disabilities.condition.ModData;
import com.disabilities.item.ModItems;
import com.disabilities.net.Net;
import com.disabilities.server.Ailments;
import com.disabilities.server.Chooser;
import com.disabilities.server.DisabilityCommand;
import com.disabilities.server.ModRules;
import com.disabilities.server.Shuffler;
import com.disabilities.server.Speech;
import com.disabilities.sound.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Disabilità Mescolate: a copy of Disabilità (1.1.0) where everybody picks three disabilities and,
 * every three minutes, they change hands ({@link Shuffler}). Each one changes how you play, and the
 * others can see it on you. Same namespace and packages as Disabilità: the two cannot be installed
 * together (fabric.mod.json "breaks").
 */
public class Disabilities implements ModInitializer {
    public static final String MODID = "disabilities";
    public static final Logger LOGGER = LoggerFactory.getLogger("Disabilità");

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
        Ailments.init();
        Speech.init();
        DisabilityCommand.init();
        Shuffler.init();
    }
}
