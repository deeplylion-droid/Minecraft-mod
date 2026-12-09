package com.dolci;

import com.dolci.network.Net;
import com.dolci.registry.ModBlockEntities;
import com.dolci.registry.ModBlocks;
import com.dolci.registry.ModEntities;
import com.dolci.registry.ModItems;
import com.dolci.registry.ModParticles;
import com.dolci.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Negozio di Dolci: props for a recorded episode in which the players open a sweet shop. Eight sweets with
 * a silly ten-second effect (on players and villagers), selling to villagers who pay with stage banknotes,
 * a cash register that shows the total, customers with a name and a character from an editable file, the
 * director's remote with the plot twists, and the furniture. No score, no timer, no chat commands needed.
 */
@Mod(DolciMod.MODID)
public final class DolciMod {
    public static final String MODID = "dolci";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DolciMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        ModItems.TABS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModSounds.SOUNDS.register(bus);
        ModParticles.PARTICLES.register(bus);
        bus.addListener(ModEntities::onAttributes);
        Net.register();
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
