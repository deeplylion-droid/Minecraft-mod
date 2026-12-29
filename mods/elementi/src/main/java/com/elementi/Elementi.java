package com.elementi;

import com.elementi.config.Settings;
import com.elementi.data.ModData;
import com.elementi.entity.ModEntities;
import com.elementi.game.Match;
import com.elementi.guide.Guide;
import com.elementi.guide.GuideNet;
import com.elementi.item.ModItems;
import com.elementi.net.Net;
import com.elementi.power.Powers;
import com.elementi.rule.Bodies;
import com.elementi.rule.DragonFart;
import com.elementi.rule.Exclusives;
import com.elementi.rule.Relics;
import com.elementi.server.ElementiCommand;
import com.elementi.server.Joining;
import com.elementi.server.ModRules;
import com.elementi.world.FastWorld;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Elementi: every player is an element, with powers, a price and one thing only he can do; together they beat the dragon. */
public class Elementi implements ModInitializer {
    public static final String ID = "elementi";
    public static final Logger LOG = LoggerFactory.getLogger("Elementi");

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
        ModRules.init();
        Net.init();
        GuideNet.init();
        Settings.init();
        Match.init();
        Bodies.init();
        Powers.init();
        Exclusives.init();
        DragonFart.init();
        Relics.init();
        Joining.init();
        Guide.init();
        FastWorld.init();
        ElementiCommand.init();
    }
}
