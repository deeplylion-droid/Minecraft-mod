package com.poliziotti.server;

import com.poliziotti.ModSounds;
import com.poliziotti.data.ModData;
import com.poliziotti.net.Net;
import com.poliziotti.role.CopRole;
import com.poliziotti.role.Tier;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/**
 * The choice at the first join: the 1 € cop or the 1,000,000 € cop (as many of each as you like). Until a player
 * has chosen the chooser stays open and nothing can hurt them. Players without the mod are sent away.
 */
public final class Chooser {
    private Chooser() {
    }

    /** Players who joined but whose client has not announced the mod yet: kicked if it never does. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Choose.TYPE, (payload, context) -> choose(context.player(), payload.tier()));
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
                        "Questo mondo usa la mod Poliziotti: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Poliziotti mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }

    private static void ready(ServerPlayer player) {
        CopRole role = ModData.role(player);
        CopTeams.put(player.level().getServer(), player, role.get());
        if (!role.settled()) {
            open(player);
        }
    }

    public static boolean isChoosing(ServerPlayer player) {
        return !ModData.role(player).settled();
    }

    public static void open(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, Net.OpenChooser.TYPE)) {
            return;
        }
        List<String> poor = new ArrayList<>();
        List<String> rich = new ArrayList<>();
        for (ServerPlayer p : player.level().getServer().getPlayerList().getPlayers()) {
            Tier t = ModData.role(p).get();
            if (p != player && t != null) {
                (t.rich() ? rich : poor).add(p.getGameProfile().name());
            }
        }
        ServerPlayNetworking.send(player, new Net.OpenChooser(poor, rich));
    }

    private static void choose(ServerPlayer player, int index) {
        Tier tier = Tier.byOrdinal(index);
        if (!isChoosing(player) || tier == null) {
            return;
        }
        assign(player, tier, true);
        // the others still choosing see who took what
        for (ServerPlayer other : player.level().getServer().getPlayerList().getPlayers()) {
            if (other != player && isChoosing(other) && !WAITING.containsKey(other.getUUID())) {
                open(other);
            }
        }
    }

    /** Makes the player this cop ({@code null} = not a cop: somebody filming) and gives what comes with it. */
    public static void assign(ServerPlayer player, @Nullable Tier tier, boolean announce) {
        Tier before = ModData.role(player).get();
        player.setAttached(ModData.ROLE, CopRole.of(tier));
        MinecraftServer server = player.level().getServer();
        CopTeams.put(server, player, tier);
        if (before != null && before != tier) {
            Kit.take(player);
        }
        if (tier == null) {
            return;
        }
        Kit.give(player, tier);
        if (player.level() instanceof ServerLevel level) {
            Pets.call(level, player, true);
        }
        player.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 18));
        player.connection.send(new ClientboundSetTitleTextPacket(tier.coloured()));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("poliziotti.tier." + tier.id() + ".motto")
                .withStyle(ChatFormatting.GRAY)));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), tier.rich() ? ModSounds.BADGE_SHINE : ModSounds.CARDBOARD,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        if (announce) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("poliziotti.announce", player.getDisplayName(), tier.coloured()).withStyle(ChatFormatting.GRAY), false);
        }
        player.sendSystemMessage(Component.translatable("poliziotti.tier." + tier.id() + ".you").withStyle(ChatFormatting.GRAY));
    }

    /** Removes the cop; with {@code reopen} the player chooses again. */
    public static void clear(ServerPlayer player, boolean reopen) {
        if (ModData.role(player).get() != null) {
            Kit.take(player);
        }
        player.setAttached(ModData.ROLE, reopen ? CopRole.NONE : CopRole.of(null));
        CopTeams.put(player.level().getServer(), player, null);
        if (reopen) {
            open(player);
        }
    }
}
