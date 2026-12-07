package com.natale.server;

import com.natale.net.Net;
import com.natale.role.Choice;
import com.natale.role.ModData;
import com.natale.role.Role;
import com.natale.role.Taken;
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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The choice at the first join: Santa (only one) or an elf of a colour nobody else has (once all eight
 * colours are taken, any colour). A player who has not picked yet gets the chooser as soon as they join and
 * cannot be hurt until they pick. Players without the mod are sent away.
 */
public final class Chooser {
    private Chooser() {
    }

    /** Players who joined but whose client has not announced the mod yet: kicked if it never does. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();
    private static final int ELVES = (1 << Role.values().length) - 2;

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Choose.TYPE, (payload, context) -> choose(context.player(), payload.role()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WAITING.remove(handler.player.getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(Chooser::tick);
        // nobody gets hurt while still choosing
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
                        "Questo mondo usa la mod Babbo Natale: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Babbo Natale mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }

    private static void ready(ServerPlayer player) {
        Choice choice = ModData.choice(player);
        MinecraftServer server = player.level().getServer();
        // keep the name in the list up to date
        setTaken(server, player, choice.get());
        RoleBody.refresh(player);
        if (!choice.settled()) {
            open(player);
        }
    }

    public static boolean isChoosing(ServerPlayer player) {
        return !ModData.choice(player).settled();
    }

    public static void open(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, Net.OpenChooser.TYPE)) {
            return;
        }
        Taken taken = taken(player.level().getServer());
        List<String> holders = new ArrayList<>();
        for (Role r : Role.values()) {
            holders.add(taken.holders(r, player.getUUID()));
        }
        ServerPlayNetworking.send(player, new Net.OpenChooser(blockedFor(player), holders));
    }

    /** Roles this player cannot pick: Santa if somebody else is Santa; colours other elves have, until all are taken. */
    public static int blockedFor(ServerPlayer player) {
        int mask = taken(player.level().getServer()).maskExcept(player.getUUID());
        int blocked = mask & 1;
        if ((mask & ELVES) != ELVES) {
            blocked |= mask & ELVES;
        }
        return blocked;
    }

    public static Taken taken(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(ModData.TAKEN, Taken.EMPTY);
    }

    private static void setTaken(MinecraftServer server, ServerPlayer player, @Nullable Role role) {
        Taken before = taken(server);
        Taken after = before.with(player.getUUID(), player.getGameProfile().name(), role);
        if (!after.equals(before)) {
            server.overworld().setAttached(ModData.TAKEN, after);
        }
        RoleTeams.put(server, player, role);
        // refresh the choosers still open (a card may have just been taken)
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (other != player && isChoosing(other) && !WAITING.containsKey(other.getUUID())) {
                open(other);
            }
        }
    }

    private static void choose(ServerPlayer player, int index) {
        Role role = Role.byOrdinal(index);
        if (!isChoosing(player) || role == null) {
            return;
        }
        if ((blockedFor(player) & (1 << role.ordinal())) != 0) {
            player.sendSystemMessage(Component.translatable("natale.chooser.taken").withStyle(ChatFormatting.RED));
            open(player);
            return;
        }
        assign(player, role, true);
    }

    /** Gives the player this role ({@code null} = none) and what comes with it. */
    public static void assign(ServerPlayer player, @Nullable Role role, boolean announce) {
        player.setAttached(ModData.CHOICE, role == null ? new Choice(-1, true) : Choice.of(role));
        MinecraftServer server = player.level().getServer();
        setTaken(server, player, role);
        RoleBody.refresh(player);
        if (role == null) {
            return;
        }
        Kit.give(player, role);
        if (announce) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable(role.isSanta() ? "natale.announce.santa" : "natale.announce.elf", player.getDisplayName(), describe(role))
                            .withStyle(ChatFormatting.GRAY), false);
        }
        player.sendSystemMessage(Component.translatable("natale.role." + role.id() + ".you").withStyle(ChatFormatting.GRAY));
    }

    /** Removes the role; with {@code reopen} the player must choose again. */
    public static void clear(ServerPlayer player, boolean reopen) {
        player.setAttached(ModData.CHOICE, new Choice(-1, !reopen));
        setTaken(player.level().getServer(), player, null);
        RoleBody.refresh(player);
        if (reopen) {
            open(player);
        }
    }

    /** The role's coloured name. */
    public static MutableComponent describe(Role role) {
        return role.title().copy().withStyle(Style.EMPTY.withColor(role.color).withBold(true));
    }
}
