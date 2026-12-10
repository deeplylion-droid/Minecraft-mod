package com.naufraghi;

import com.naufraghi.block.ModBlocks;
import com.naufraghi.data.ModData;
import com.naufraghi.item.ModItems;
import com.naufraghi.server.NaufraghiCommand;
import com.naufraghi.server.ServerEvents;
import com.naufraghi.survival.ThirstEffect;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Naufraghi: survival on a desert island in an endless ocean (Raft-like), for Minecraft 26.3.
 */
public class Naufraghi implements ModInitializer {
    public static final String MOD_ID = "naufraghi";
    public static final Logger LOGGER = LoggerFactory.getLogger("Naufraghi");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        com.naufraghi.effect.ModEffects.init();
        ThirstEffect.init();
        com.naufraghi.survival.SkinCareEffect.init();
        ModBlocks.init();
        com.naufraghi.world.ModFeatures.init();
        com.naufraghi.world.ShellLoot.init();
        ModItems.init();
        ModData.init();
        com.naufraghi.entity.ModEntities.init();
        com.naufraghi.server.ModRules.init();
        com.naufraghi.net.Net.init();
        com.naufraghi.pile.PileRecipes.init();
        com.naufraghi.quest.Chapters.init();
        ServerEvents.init();
        com.naufraghi.wreck.Wreck.init();
        com.naufraghi.world.Islands.init();
        com.naufraghi.world.PlacedStructure.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> NaufraghiCommand.register(dispatcher));
    }
}
