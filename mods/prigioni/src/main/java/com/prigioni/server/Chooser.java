package com.prigioni.server;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Role;
import com.prigioni.data.Side;
import com.prigioni.net.Net;
import com.prigioni.net.Sync;
import com.prigioni.prison.Inmates;
import com.prigioni.prison.Places;
import com.prigioni.prison.PrisonData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The choice at the first join, four cards: director of the poor prison, director of the rich one, prisoner of
 * the poor one, prisoner of the rich one. Until a player has chosen the chooser stays open and nothing can hurt
 * them. Players without the mod are sent away.
 */
public final class Chooser {
    private Chooser() {
    }

    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Choose.TYPE, (payload, context) -> choose(context.player(), payload.card()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WAITING.remove(handler.player.getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(Chooser::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p) || !isChoosing(p));
    }

    private static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) {
            return;
        }
        var it = WAITING.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (ServerPlayNetworking.canSend(player, Net.OpenChooser.TYPE)) {
                it.remove();
                ready(player);
            } else if (e.getValue() > 100) {
                it.remove();
                player.connection.disconnect(Component.literal(
                        "Questo mondo usa la mod Prigioni: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Prigioni mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }

    private static void ready(ServerPlayer player) {
        refreshTeam(player);
        Sync.sendTo(player);
        if (!ModData.role(player).settled()) {
            open(player);
        }
    }

    public static boolean isChoosing(ServerPlayer player) {
        return !ModData.role(player).settled();
    }

    public static void refreshTeam(ServerPlayer player) {
        Teams.put(player.level().getServer(), player, ModData.role(player));
    }

    public static void open(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, Net.OpenChooser.TYPE)) {
            return;
        }
        List<List<String>> names = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            names.add(new ArrayList<>());
        }
        for (ServerPlayer p : player.level().getServer().getPlayerList().getPlayers()) {
            int card = ModData.role(p).card();
            if (p != player && card >= 0) {
                names.get(card).add(p.getGameProfile().name());
            }
        }
        ServerPlayNetworking.send(player, new Net.OpenChooser(names.get(0), names.get(1), names.get(2), names.get(3)));
    }

    private static void choose(ServerPlayer player, int card) {
        Role role = Role.ofCard(card);
        if (!isChoosing(player) || role == null) {
            return;
        }
        assign(player, role, true);
        for (ServerPlayer other : player.level().getServer().getPlayerList().getPlayers()) {
            if (other != player && isChoosing(other) && !WAITING.containsKey(other.getUUID())) {
                open(other);
            }
        }
    }

    /** Makes the player a director or a prisoner and gives what comes with it. */
    public static void assign(ServerPlayer player, Role role, boolean announce) {
        Role before = ModData.role(player);
        MinecraftServer server = player.level().getServer();
        if (before.isPrisoner()) {
            Inmates.free(player, false, false);
        }
        if (before.isDirector() && !role.isDirector()) {
            Kit.take(player);
        }
        player.setAttached(ModData.ROLE, role);
        refreshTeam(player);
        Side side = role.side();
        if (side == null) {
            Sync.dirty();
            return;
        }
        Component what = Component.translatable(role.prisoner() ? "prigioni.role.prisoner" : "prigioni.role.director", side.title());
        player.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 18));
        player.connection.send(new ClientboundSetTitleTextPacket(what));
        if (role.isDirector()) {
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("prigioni.role.director." + side.id() + ".motto")
                    .withStyle(ChatFormatting.GRAY)));
            Kit.give(player, side, true);
            Vec3 spawn = Places.spawn(server, side);
            if (spawn != null && PrisonData.get(server).built && PrisonData.get(server).prison(side).tier > 0) {
                player.teleportTo(spawn.x, spawn.y, spawn.z);
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CASH, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else {
            Inmates.admit(player, side);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CELL_DOOR_CLOSE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        if (announce) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("prigioni.announce", player.getDisplayName(), what)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        Sync.dirty();
    }

    /** Back to the choice. */
    public static void reopen(ServerPlayer player) {
        Role before = ModData.role(player);
        if (before.isPrisoner()) {
            Inmates.free(player, false);
            return;
        }
        if (before.isDirector()) {
            Kit.take(player);
        }
        player.setAttached(ModData.ROLE, Role.NONE);
        refreshTeam(player);
        open(player);
    }
}
