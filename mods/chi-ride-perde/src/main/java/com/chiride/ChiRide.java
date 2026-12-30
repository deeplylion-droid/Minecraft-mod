package com.chiride;

import com.chiride.config.Settings;
import com.chiride.game.Ghosts;
import com.chiride.game.Match;
import com.chiride.guide.Guide;
import com.chiride.guide.GuideNet;
import com.chiride.net.Net;
import com.chiride.server.Joining;
import com.chiride.server.ModRules;
import com.chiride.server.RisateCommand;
import com.chiride.voice.Voices;
import com.chiride.world.FastWorld;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Chi Ride Perde: whoever laughs in the voice chat loses a heart and becomes a bit more of a clown. */
public class ChiRide implements ModInitializer {
    public static final String ID = "chiride";
    public static final Logger LOG = LoggerFactory.getLogger("ChiRidePerde");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModRules.init();
        Net.init();
        GuideNet.init();
        Settings.init();
        Voices.init();
        Match.init();
        Ghosts.init();
        Joining.init();
        Guide.init();
        FastWorld.init();
        RisateCommand.init();
    }
}
