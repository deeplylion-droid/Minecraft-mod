package com.natale;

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
        LOG.info("Babbo Natale is coming to town");
    }
}
