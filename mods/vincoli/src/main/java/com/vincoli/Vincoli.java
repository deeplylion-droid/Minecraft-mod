package com.vincoli;

import com.vincoli.config.Settings;
import com.vincoli.data.ModData;
import com.vincoli.game.Match;
import com.vincoli.guide.Guide;
import com.vincoli.guide.GuideNet;
import com.vincoli.net.Net;
import com.vincoli.rule.Bodies;
import com.vincoli.rule.Gates;
import com.vincoli.rule.SharedLife;
import com.vincoli.rule.Ties;
import com.vincoli.server.Joining;
import com.vincoli.server.ModRules;
import com.vincoli.server.VincoliCommand;
import com.vincoli.world.FastWorld;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Vincoli: everybody can do one thing only (or has something wrong with him), and together they finish Minecraft. */
public class Vincoli implements ModInitializer {
    public static final String ID = "vincoli";
    public static final Logger LOG = LoggerFactory.getLogger("Vincoli");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModData.init();
        ModRules.init();
        Net.init();
        GuideNet.init();
        Settings.init();
        Match.init();
        Gates.init();
        Bodies.init();
        SharedLife.init();
        Ties.init();
        Joining.init();
        Guide.init();
        FastWorld.init();
        VincoliCommand.init();
    }
}
