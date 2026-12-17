package com.prigioni;

import com.prigioni.block.ModBlocks;
import com.prigioni.data.ModData;
import com.prigioni.entity.ModEntities;
import com.prigioni.event.Bosses;
import com.prigioni.event.Finale;
import com.prigioni.event.Riots;
import com.prigioni.item.ModItems;
import com.prigioni.market.Market;
import com.prigioni.net.Net;
import com.prigioni.phone.Phone;
import com.prigioni.prison.Layout;
import com.prigioni.prison.Prisons;
import com.prigioni.server.Chooser;
import com.prigioni.server.Kit;
import com.prigioni.server.ModRules;
import com.prigioni.server.PrigioniCommand;
import com.prigioni.server.Protection;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Prigioni: the rich prison against the poor prison. Two prisons side by side on a road, a market in the middle;
 * the directors buy, upgrade and defend, the prisoners (people and players) escape, riot and dig.
 */
public final class Prigioni implements ModInitializer {
    public static final String MOD_ID = "prigioni";
    public static final Logger LOG = LoggerFactory.getLogger("Prigioni");
    /** Extra lines in the log (the NPCs' paths): a file {@code prigioni.debug} in the server folder, or {@code -Dprigioni.debug=true}. */
    public static final boolean DEBUG = Boolean.getBoolean("prigioni.debug") || java.nio.file.Files.exists(java.nio.file.Path.of("prigioni.debug"));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModParticles.init();
        ModBlocks.init();
        ModItems.init();
        ModEntities.init();
        ModData.init();
        ModRules.init();
        Net.init();

        ServerPlayNetworking.registerGlobalReceiver(Net.TerminalAction.TYPE, (p, ctx) -> Prisons.terminal(ctx.player(), p.action(), p.amount()));
        ServerPlayNetworking.registerGlobalReceiver(Net.ShopAction.TYPE, (p, ctx) -> Market.action(ctx.player(), p.index(), p.sell()));
        ServerPlayNetworking.registerGlobalReceiver(Net.PhoneAction.TYPE, (p, ctx) -> Phone.handle(ctx.player(), p));
        ServerPlayNetworking.registerGlobalReceiver(Net.Shout.TYPE, (p, ctx) -> Riots.shout(ctx.player()));

        com.prigioni.prison.Stage.init();
        com.prigioni.vehicle.Vehicle.initTicket();
        com.prigioni.market.Market.init();
        Chooser.init();
        Kit.init();
        Protection.init();
        PrigioniCommand.init();

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                com.prigioni.prison.Stage.tick(server);
                Prisons.tick(server);
                Bosses.tick(server);
                Finale.tick(server);
            } catch (RuntimeException e) {
                LOG.error("Prison tick failed", e);
            }
        });
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, ok) -> Layout.clear());
        ServerLifecycleEvents.SERVER_STARTED.register(server -> Layout.clear());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> com.prigioni.prison.Stage.stopped());
        LOG.info("Prigioni ready");
    }
}
