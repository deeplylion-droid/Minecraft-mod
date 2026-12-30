package com.canta;

import com.canta.config.Settings;
import com.canta.game.Show;
import com.canta.guide.Guide;
import com.canta.guide.GuideNet;
import com.canta.item.ModItems;
import com.canta.item.Props;
import com.canta.net.Net;
import com.canta.server.CantaCommand;
import com.canta.server.Joining;
import com.canta.server.ModRules;
import com.canta.voice.Microphone;
import com.canta.world.FastWorld;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Canta e Cammina: everybody can move only while the singer sings. */
public class Canta implements ModInitializer {
    public static final String ID = "canta";
    public static final Logger LOG = LoggerFactory.getLogger("Canta");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModItems.init();
        Props.init();
        ModRules.init();
        Net.init();
        GuideNet.init();
        Settings.init();
        Microphone.init();
        Show.init();
        Joining.init();
        Guide.init();
        FastWorld.init();
        CantaCommand.init();
    }
}
