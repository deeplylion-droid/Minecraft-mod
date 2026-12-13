package com.naufraghi.server;

import com.naufraghi.Naufraghi;
import com.naufraghi.survival.ThirstLogic;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Hooks the server-side systems to the game's events. */
public final class ServerEvents {
    private ServerEvents() {
    }

    public static void init() {
        com.naufraghi.survival.IslandInteractions.init();
        com.naufraghi.escape.Vaults.init();
        com.naufraghi.escape.Escape.init();
        ServerTickEvents.END_SERVER_TICK.register(ServerEvents::tick);
        // inside the anaconda: no drowning, no suffocating in the ground, no falling; only the snake hurts
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(com.naufraghi.entity.Anaconda.holding(entity) && (source.is(net.minecraft.world.damagesource.DamageTypes.DROWN)
                        || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(net.minecraft.world.damagesource.DamageTypes.FALL)
                        || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)
                        || source.is(net.minecraft.world.damagesource.DamageTypes.FLY_INTO_WALL))));
        // thrown into the sky by the whale: wherever they come down, the fall does not hurt
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(source.is(net.minecraft.world.damagesource.DamageTypes.FALL) && com.naufraghi.whale.Whales.noFall(entity)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ThirstLogic.forget(handler.player);
            com.naufraghi.survival.SunburnLogic.forget(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            ThirstLogic.forget(newPlayer);
            com.naufraghi.survival.SunburnLogic.forget(newPlayer);
            if (!alive) {
                Sleep.respawn(newPlayer);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            com.naufraghi.quest.Quests.sync(handler.player);
            com.naufraghi.rescue.Ships.sync(handler.player);
            com.naufraghi.wreck.Wreck.sync(handler.player);
            com.naufraghi.escape.Vaults.sync(handler.player);
            com.naufraghi.escape.Pirates.sync(handler.player);
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
                com.naufraghi.quest.Quests.onDeath(entity));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof net.minecraft.world.entity.item.ItemEntity item) {
                Slips.dropped(item);
            }
        });
    }

    private static void tick(MinecraftServer server) {
        try {
            Days.tick(server);
            com.naufraghi.quest.Quests.tick(server);
            com.naufraghi.shell.Tide.tick(server.overworld());
            Sleep.tick(server.overworld());
            com.naufraghi.rescue.Ships.tick(server.overworld());
            com.naufraghi.wreck.Wreck.tick(server.overworld());
            com.naufraghi.world.Islands.tick(server.overworld());
            com.naufraghi.whale.Whales.tick(server.overworld());
            try {
                com.naufraghi.turtle.Hatching.tick(server.overworld());
            } catch (RuntimeException e) {
                // the turtles must never stop a server
                com.naufraghi.Naufraghi.LOGGER.error("The turtles' evening failed", e);
            }
            Storm.tick(server.overworld());
            com.naufraghi.escape.Temple.tick();
            com.naufraghi.escape.Escape.tick(server.overworld());
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                com.naufraghi.escape.Diving.tick(p);
                ThirstLogic.tick(p);
                com.naufraghi.survival.SunburnLogic.tick(p);
                com.naufraghi.survival.Clothes.tick(p);
            }
            for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
                com.naufraghi.raft.Sea sea = com.naufraghi.raft.Sea.get(level);
                sea.tick(level);
                com.naufraghi.pile.PileCrafting.tick(level);
                Slips.tick(level);
                if (level.getGameRules().get(ModRules.DEBRIS)) {
                    com.naufraghi.raft.DebrisSpawner.tick(level);
                }
                com.naufraghi.raft.SharkSpawner.tick(level);
                com.naufraghi.raft.AnacondaSpawner.tick(level);
                com.naufraghi.raft.CritterSpawner.tick(level);
                com.naufraghi.raft.ClamSpawner.tick(level);
                if (level.getGameTime() % 40 == 0) {
                    com.naufraghi.net.Net.SeaState st = new com.naufraghi.net.Net.SeaState(sea.windAngle(), sea.windStrength(), sea.currentAngle());
                    for (ServerPlayer p : level.players()) {
                        if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, com.naufraghi.net.Net.SeaState.TYPE)) {
                            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, st);
                        }
                    }
                }
            }
        } catch (RuntimeException e) {
            Naufraghi.LOGGER.error("Naufraghi server tick", e);
        }
    }
}
