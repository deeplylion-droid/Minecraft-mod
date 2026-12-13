package com.poliziotti;

import com.poliziotti.crime.Director;
import com.poliziotti.crime.Radio;
import com.poliziotti.data.ModData;
import com.poliziotti.entity.ModEntities;
import com.poliziotti.item.ModItems;
import com.poliziotti.net.Net;
import com.poliziotti.server.Chooser;
import com.poliziotti.server.Gadgets;
import com.poliziotti.server.Kit;
import com.poliziotti.server.ModRules;
import com.poliziotti.server.PoliziaCommand;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Poliziotto da 1€ vs poliziotto da 1.000.000€: the players are cops, each one either the cheap one
 * (cardboard, string and a chicken) or the millionaire (gold, lasers and a K9). Some villagers are
 * crooks: they rob houses, pickpocket, steal animals, spray graffiti, break windows and mug the
 * other villagers, and when caught they run and fight back.
 */
public class Poliziotti implements ModInitializer {
    public static final String MOD_ID = "poliziotti";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModData.init();
        ModRules.init();
        ModSounds.init();
        ModParticles.init();
        ModEntities.init();
        ModItems.init();
        Net.init();
        Chooser.init();
        Kit.init();
        Gadgets.init();
        Director.init();
        Radio.init();
        PoliziaCommand.init();
        LOG.info("Poliziotti: in servizio");
    }
}
