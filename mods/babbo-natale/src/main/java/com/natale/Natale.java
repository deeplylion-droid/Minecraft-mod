package com.natale;

import com.natale.block.ModBlocks;
import com.natale.boss.GiantReindeer;
import com.natale.entity.ModEntities;
import com.natale.item.ModComponents;
import com.natale.item.ModItems;
import com.natale.net.Net;
import com.natale.power.Naughtiness;
import com.natale.power.Powers;
import com.natale.role.ModData;
import com.natale.server.Chooser;
import com.natale.server.Kit;
import com.natale.server.NataleCommand;
import com.natale.server.RoleBody;
import com.natale.sound.ModSounds;
import com.natale.world.FastWorld;
import com.natale.world.Spawns;
import com.natale.world.WorldCommand;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Babbo Natale: one Santa, his elves in 3D costumes, gifts, reindeer and the Giant Reindeer instead of the Ender Dragon. */
public class Natale implements ModInitializer {
    public static final String MOD_ID = "natale";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModData.init();
        ModSounds.init();
        ModParticles.init();
        ModComponents.init();
        ModBlocks.init();
        ModEntities.init();
        ModItems.init();
        Net.init();
        Chooser.init();
        RoleBody.init();
        Kit.init();
        Naughtiness.init();
        Powers.init();
        Spawns.init();
        FastWorld.init();
        WorldCommand.init();
        GiantReindeer.init();
        NataleCommand.init();
        LOG.info("Babbo Natale is coming to town");
    }
}
