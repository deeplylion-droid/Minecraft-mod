package com.soldi;

import com.soldi.block.ModBlocks;
import com.soldi.config.PriceList;
import com.soldi.economy.Earnings;
import com.soldi.economy.Expenses;
import com.soldi.entity.ModEntities;
import com.soldi.game.Directing;
import com.soldi.game.Match;
import com.soldi.guide.Guide;
import com.soldi.item.ModItems;
import com.soldi.net.Net;
import com.soldi.server.Joining;
import com.soldi.server.Keeper;
import com.soldi.server.ModRules;
import com.soldi.server.Remote;
import com.soldi.server.SoldiCommand;
import com.soldi.world.FastWorld;
import com.soldi.world.WorldCommand;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Soldi: everybody has a wallet, everything costs, and who reaches zero is out. */
public class Soldi implements ModInitializer {
    public static final String ID = "soldi";
    public static final Logger LOG = LoggerFactory.getLogger("Soldi");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModItems.init();
        ModBlocks.init();
        ModEntities.init();
        ModRules.init();
        Net.init();
        PriceList.init();
        Match.init();
        Directing.init();
        Expenses.init();
        Earnings.init();
        Keeper.init();
        Remote.init();
        Joining.init();
        Guide.init();
        FastWorld.init();
        WorldCommand.init();
        SoldiCommand.init();
    }
}
