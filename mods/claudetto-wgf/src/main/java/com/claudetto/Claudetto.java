package com.claudetto;

import com.claudetto.bot.BotSkin;
import com.claudetto.bot.Bots;
import com.claudetto.brain.Brain;
import com.claudetto.brain.Keys;
import com.claudetto.command.ClaudettoCommand;
import com.claudetto.config.Config;
import com.claudetto.net.SkinPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** ClaudettoWGF: Claude joins the world as a player. Everything that thinks or talks runs on the server. */
public final class Claudetto implements ModInitializer {
    public static final String MOD_ID = "claudetto";
    public static final Logger LOG = LoggerFactory.getLogger("ClaudettoWGF");
    /** With a file named claudetto.debug in the server folder the log tells what he does and thinks, step by step. */
    public static final boolean DEBUG = java.nio.file.Files.exists(java.nio.file.Path.of("claudetto.debug")) || Boolean.getBoolean("claudetto.debug");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Config.load();
        BotSkin.load();
        PayloadTypeRegistry.clientboundPlay().register(SkinPayload.TYPE, SkinPayload.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> ClaudettoCommand.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(Bots::serverTick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!Bots.isBot(handler.player)) {
                BotSkin.sendTo(handler.player);
                Brain.onPlayerJoined(server, handler.player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Bots.onDisconnected(handler.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(Bots::onStopping);
        Brain.registerEvents();
        Keys.registerChatGuard();
    }
}
