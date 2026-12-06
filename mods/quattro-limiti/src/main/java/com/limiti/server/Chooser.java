package com.limiti.server;

import com.limiti.Limiti;
import com.limiti.guide.Guide;
import com.limiti.item.ModItems;
import com.limiti.limit.Choice;
import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import com.limiti.limit.Taken;
import com.limiti.net.Net;
import com.limiti.voice.VoiceGate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The mandatory choice: a player who has not picked yet gets the chooser as soon as they join and
 * cannot be hurt until they pick. The server checks every choice (with the "unique" rule a limit
 * someone else has is free only once all four are taken), then tells everybody.
 */
public final class Chooser {
    private Chooser() {
    }

    public static final FontDescription BADGE_FONT = new FontDescription.Resource(Limiti.id("badges"));

    /** Players who joined but whose client has not announced the mod yet: kicked if it never does. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Choose.TYPE, (payload, context) -> choose(context.player(), payload.limit()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> WAITING.put(handler.player.getUUID(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            WAITING.remove(handler.player.getUUID());
            VoiceGate.forget(handler.player.getUUID());
        });
        ServerTickEvents.END_SERVER_TICK.register(Chooser::tick);
        // nobody gets hurt while still choosing
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p) || !isChoosing(p));
        // the blind get a new cane when they respawn (the old one fell where they died, in the dark)
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
            // read the old player: Fabric copies the attachments in its own AFTER_RESPAWN listener, which may run after this one
            if (!alive && ModData.has(oldPlayer, Limit.BLIND)) {
                giveCane(player);
            }
        });
    }

    private static void giveCane(ServerPlayer player) {
        if (!hasCane(player)) {
            ItemStack cane = new ItemStack(ModItems.WHITE_CANE);
            if (!player.getInventory().add(cane)) {
                player.drop(cane, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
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
                        "Questo mondo usa la mod Quattro Limiti: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Quattro Limiti mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }

    private static void ready(ServerPlayer player) {
        Choice choice = ModData.choice(player);
        MinecraftServer server = player.level().getServer();
        // keep the name in the list up to date (also sends the roster)
        setTaken(server, player.getUUID(), player.getGameProfile().name(), choice.get());
        VoiceGate.update(player);
        Guide.sendTo(player);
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
        for (Limit l : Limit.values()) {
            holders.add(taken.holders(l, player.getUUID()));
        }
        ServerPlayNetworking.send(player, new Net.OpenChooser(blockedFor(player), holders));
    }

    /** Limits this player cannot pick: someone else has them and another limit is still free (0 if the rule is off). */
    public static int blockedFor(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (!server.getGameRules().get(ModRules.UNIQUE)) {
            return 0;
        }
        int mask = taken(server).maskExcept(player.getUUID());
        return mask == Limit.ALL_MASK ? 0 : mask;
    }

    public static Taken taken(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(ModData.TAKEN, Taken.EMPTY);
    }

    private static void setTaken(MinecraftServer server, UUID id, String name, Limit limit) {
        Taken before = taken(server);
        Taken after = before.with(id, name, limit);
        if (!after.equals(before)) {
            server.overworld().setAttached(ModData.TAKEN, after);
        }
        broadcastRoster(server);
    }

    /** Sends everyone's limit to every client (tab list badges), and refreshes the choosers still open. */
    public static void broadcastRoster(MinecraftServer server) {
        Map<UUID, Integer> limits = new HashMap<>();
        for (Map.Entry<UUID, Taken.Entry> e : taken(server).entries().entrySet()) {
            Limit l = e.getValue().get();
            if (l != null) {
                limits.put(e.getKey(), l.ordinal());
            }
        }
        Net.Roster roster = new Net.Roster(limits);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(player, Net.Roster.TYPE)) {
                ServerPlayNetworking.send(player, roster);
                if (isChoosing(player) && !WAITING.containsKey(player.getUUID())) {
                    open(player);
                }
            }
        }
    }

    private static void choose(ServerPlayer player, int index) {
        Limit limit = Limit.byOrdinal(index);
        if (!isChoosing(player) || limit == null) {
            return;
        }
        if ((blockedFor(player) & limit.bit()) != 0) {
            player.sendSystemMessage(Component.translatable("limiti.chooser.taken").withStyle(ChatFormatting.RED));
            open(player);
            return;
        }
        assign(player, limit, true);
    }

    /** Gives the player this limit ({@code null} = none) and what comes with it. */
    public static void assign(ServerPlayer player, Limit limit, boolean announce) {
        player.setAttached(ModData.CHOICE, new Choice(limit == null ? -1 : limit.ordinal(), true));
        MinecraftServer server = player.level().getServer();
        setTaken(server, player.getUUID(), player.getGameProfile().name(), limit);
        VoiceGate.update(player);
        Hands.refresh(player);
        if (limit == null) {
            return;
        }
        if (limit == Limit.BLIND) {
            giveCane(player);
        }
        if (announce) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("limiti.announce", player.getDisplayName(), describe(limit)).withStyle(ChatFormatting.GRAY), false);
        }
        player.sendSystemMessage(Component.empty().append(describe(limit)).append(Component.literal("\n"))
                .append(limit.forYou().withStyle(ChatFormatting.GRAY)));
    }

    private static boolean hasCane(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(ModItems.WHITE_CANE)) {
                return true;
            }
        }
        return false;
    }

    /** Removes the limit; with {@code reopen} the player must choose again. */
    public static void clear(ServerPlayer player, boolean reopen) {
        player.setAttached(ModData.CHOICE, new Choice(-1, !reopen));
        setTaken(player.level().getServer(), player.getUUID(), player.getGameProfile().name(), null);
        VoiceGate.update(player);
        Hands.refresh(player);
        if (reopen) {
            open(player);
        }
    }

    /** Icon and coloured name, with what it does as hover text. */
    public static MutableComponent describe(Limit l) {
        MutableComponent hover = l.displayName().withStyle(Style.EMPTY.withColor(l.color).withBold(true))
                .append(Component.literal("\n"))
                .append(l.forYou().withStyle(ChatFormatting.GRAY));
        return Component.empty()
                .append(badge(String.valueOf(l.glyph())))
                .append(Component.literal(" "))
                .append(l.displayName().withStyle(Style.EMPTY.withColor(l.color)))
                .withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(hover)));
    }

    /** Text in the icon font (white, so the icons keep their colours). */
    public static MutableComponent badge(String glyphs) {
        return Component.literal(glyphs).withStyle(Style.EMPTY.withFont(BADGE_FONT).withColor(ChatFormatting.WHITE)
                .withBold(false).withItalic(false));
    }
}
