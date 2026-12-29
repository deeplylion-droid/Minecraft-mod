package com.disabilities.server;

import com.disabilities.Disabilities;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Status;
import com.disabilities.condition.Taken;
import com.disabilities.item.ModItems;
import com.disabilities.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The mandatory choice: a player who has not picked yet gets the chooser screen as soon as they
 * join, and cannot be hurt until they pick. The server checks every choice (from min_picks to
 * max_picks conditions that go together, not taken by someone else when the "unique" rule is on),
 * then tells everybody.
 */
public final class Chooser {
    private Chooser() {
    }

    public static final FontDescription BADGE_FONT = new FontDescription.Resource(Disabilities.id("badges"));

    /** Players who joined but whose client has not announced the mod yet: kicked if it never does. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Choose.TYPE, (payload, context) -> choose(context.player(), payload.mask()));
    }

    public static void onJoin(ServerPlayer player) {
        WAITING.put(player.getUUID(), 0);
    }

    /** Called every server tick: finishes the join of players whose client is ready. */
    public static void tick(MinecraftServer server) {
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
                        "Questo mondo usa la mod Disabilità: installala (con Fabric API) per entrare.\n"
                                + "This world uses the Disabilità mod: install it (with Fabric API) to join."));
            } else {
                e.setValue(e.getValue() + 1);
            }
        }
    }

    private static void ready(ServerPlayer player) {
        if (AllAtOnce.ready(player)) {
            Reroll.sendTo(player);
            return;
        }
        Picks picks = ModData.picks(player);
        Body.refresh(player);
        Reroll.sendTo(player);
        if (!picks.isEmpty()) {
            // keep the name in the list up to date (also sends the roster)
            setTaken(player.level().getServer(), player.getUUID(), player.getGameProfile().name(), picks.mask());
        } else {
            broadcastRoster(player.level().getServer());
        }
        if (!picks.settled()) {
            open(player);
        }
    }

    public static boolean isChoosing(ServerPlayer player) {
        return !ModData.picks(player).settled();
    }

    public static void open(ServerPlayer player) {
        if (Reroll.randomMode(player.level().getServer())) {
            dealFirst(player);
            return;
        }
        if (ServerPlayNetworking.canSend(player, Net.OpenChooser.TYPE)) {
            MinecraftServer server = player.level().getServer();
            long taken = takenFor(player);
            if (taken == 0 && server.getGameRules().get(ModRules.UNIQUE) && taken(server).maskExcept(player.getUUID()) != 0) {
                player.sendSystemMessage(Component.translatable("disabilities.chooser.all_taken").withStyle(ChatFormatting.GOLD));
            }
            ServerPlayNetworking.send(player, new Net.OpenChooser(taken, ModRules.minPicks(server), ModRules.maxPicks(server)));
        }
    }

    /**
     * Conditions this player cannot pick because someone else has them (0 if the rule is off, or if
     * the free ones are not enough for a valid choice any more: then everything is allowed).
     */
    public static long takenFor(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (!server.getGameRules().get(ModRules.UNIQUE)) {
            return 0;
        }
        long taken = taken(server).maskExcept(player.getUUID());
        if (!Condition.canPick(Condition.allMask() & ~taken, ModRules.minPicks(server))) {
            return 0;
        }
        return taken;
    }

    public static Taken taken(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(ModData.TAKEN, Taken.EMPTY);
    }

    private static void setTaken(MinecraftServer server, UUID id, String name, long mask) {
        Taken before = taken(server);
        Taken after = before.with(id, name, mask);
        if (!after.equals(before)) {
            server.overworld().setAttached(ModData.TAKEN, after);
            refreshChoosers(server, id);
        }
        broadcastRoster(server);
    }

    /**
     * Someone's conditions changed: whoever is still choosing sees at once the cards just taken (or
     * freed), instead of finding out when they confirm. With 8 players picking up to 4 each at the
     * same time it happens often.
     */
    private static void refreshChoosers(MinecraftServer server, UUID changed) {
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (!other.getUUID().equals(changed) && isChoosing(other) && ServerPlayNetworking.canSend(other, Net.OpenChooser.TYPE)) {
                ServerPlayNetworking.send(other, new Net.OpenChooser(takenFor(other), ModRules.minPicks(server), ModRules.maxPicks(server)));
            }
        }
    }

    /** Sends everyone's conditions to every client (tab list badges). */
    public static void broadcastRoster(MinecraftServer server) {
        Map<UUID, Long> masks = new HashMap<>();
        for (Map.Entry<UUID, Taken.Entry> e : taken(server).entries().entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            // every disability at once (1.3.0): the list shows how many they still have, resting ones too
            masks.put(e.getKey(), p != null && AllAtOnce.in(p) ? ModData.hand(p).pool() : e.getValue().mask());
        }
        Net.Roster roster = new Net.Roster(masks);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(player, Net.Roster.TYPE)) {
                ServerPlayNetworking.send(player, roster);
            }
        }
    }

    private static void choose(ServerPlayer player, long mask) {
        if (!isChoosing(player)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (!Picks.isValidChoice(mask, ModRules.minPicks(server), ModRules.maxPicks(server))) {
            open(player);
            return;
        }
        if ((mask & takenFor(player)) != 0) {
            player.sendSystemMessage(Component.translatable("disabilities.chooser.taken").withStyle(ChatFormatting.RED));
            open(player);
            return;
        }
        assign(player, mask, true);
    }

    /**
     * Random mode: the server deals the conditions instead of opening the chooser (when a player joins
     * for the first time, after {@code /disabilita scegli}, after a death with reroll_on_death).
     */
    public static void dealFirst(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        long before = ModData.picks(player).mask();
        long mask = Reroll.randomHand(server, player, Reroll.perPlayer(server), before);
        if (mask == -1L) {
            return;
        }
        Reroll.sendDealt(player, 0, before, mask, null);
        takeAids(player, before & ~mask);
        assign(player, mask, true);
        Reroll.effects(player, mask);
    }

    /**
     * New conditions dealt every few minutes: the aids of the conditions the player lost go away (the
     * new holder gets their own), so nobody ends up with a pile of canes.
     */
    public static void deal(ServerPlayer player, long mask) {
        long before = ModData.picks(player).mask();
        // the old aids go first, so a new one can take the slot that was freed
        takeAids(player, before & ~mask);
        assign(player, mask, false);
    }

    /**
     * "Every disability at once" (1.3.0): these are at work now. Whatever stays goes on as it was (a cast, the sugar,
     * the timers), what goes away stops at once, what comes starts soon.
     */
    public static void swap(ServerPlayer player, long mask) {
        long before = ModData.picks(player).mask();
        long lost = before & ~mask;
        takeAids(player, lost);
        Ailments.dropped(player, lost);
        player.setAttached(ModData.PICKS, new Picks(mask, true));
        setTaken(player.level().getServer(), player.getUUID(), player.getGameProfile().name(), mask);
        Ailments.gained(player, mask & ~before);
        Body.refresh(player);
        giveAids(player, false);
    }

    /** Takes away the cane, the inhaler, the bandages and the insulin pen of conditions the player no longer has. */
    public static void takeAids(ServerPlayer player, long lost) {
        List<Item> items = new ArrayList<>();
        if ((lost & Condition.BLIND.bit()) != 0) {
            items.add(ModItems.WHITE_CANE);
        }
        if ((lost & Condition.ASTHMA.bit()) != 0) {
            items.add(ModItems.INHALER);
        }
        if ((lost & Condition.HEMOPHILIA.bit()) != 0) {
            items.add(ModItems.BANDAGE);
        }
        if ((lost & Condition.DIABETES.bit()) != 0) {
            items.add(ModItems.INSULIN_PEN);
        }
        if (items.isEmpty()) {
            return;
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (items.contains(inv.getItem(i).getItem())) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (items.contains(player.containerMenu.getCarried().getItem())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    /** Gives the player these conditions (and the aids that come with them). */
    public static void assign(ServerPlayer player, long mask, boolean announce) {
        // the aids of the conditions that go away go too (the cane, the inhaler...)
        takeAids(player, ModData.picks(player).mask() & ~mask);
        player.setAttached(ModData.PICKS, new Picks(mask, true));
        player.setAttached(ModData.SYMPTOMS, com.disabilities.condition.Symptoms.NONE);
        MoreAilments.forget(player);
        player.setAttached(ModData.STATUS, Status.NONE);
        MinecraftServer server = player.level().getServer();
        setTaken(server, player.getUUID(), player.getGameProfile().name(), mask);
        Ailments.forget(player);
        Body.refresh(player);
        giveAids(player, false);
        List<Condition> list = Picks.list(mask);
        if (announce && !list.isEmpty()) {
            MutableComponent names = Component.empty();
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    names.append(Component.translatable(i == list.size() - 1 ? "disabilities.and" : "disabilities.comma"));
                }
                names.append(describe(list.get(i)));
            }
            server.getPlayerList().broadcastSystemMessage(Component.translatable(Reroll.randomMode(server) ? "disabilities.announce_random"
                    : "disabilities.announce", player.getDisplayName(), names).withStyle(ChatFormatting.GRAY), false);
        }
        for (Condition c : list) {
            player.sendSystemMessage(Component.empty().append(describe(c)).append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                    .append(c.forYou().withStyle(ChatFormatting.GRAY)));
        }
    }

    /** Removes the conditions; with {@code reopen} the player must choose again, otherwise they stay without. */
    public static void clear(ServerPlayer player, boolean reopen) {
        if (reopen && Reroll.randomMode(player.level().getServer())) {
            // random mode: straight to a new random hand (the old one is avoided)
            dealFirst(player);
            return;
        }
        takeAids(player, ModData.picks(player).mask());
        player.setAttached(ModData.PICKS, new Picks(0, !reopen));
        player.setAttached(ModData.STATUS, Status.NONE);
        player.setAttached(ModData.SYMPTOMS, com.disabilities.condition.Symptoms.NONE);
        MoreAilments.forget(player);
        setTaken(player.level().getServer(), player.getUUID(), player.getGameProfile().name(), 0);
        Ailments.forget(player);
        Body.refresh(player);
        if (reopen) {
            open(player);
        }
    }

    /** Icon and coloured name, with what it does as hover text. */
    public static MutableComponent describe(Condition c) {
        MutableComponent hover = c.displayName().withStyle(Style.EMPTY.withColor(c.color).withBold(true))
                .append(Component.literal("\n"))
                .append(c.forYou().withStyle(ChatFormatting.GRAY))
                .append(Component.literal("\n"))
                .append(c.forOthers().withStyle(ChatFormatting.DARK_GRAY));
        return Component.empty()
                .append(badge(String.valueOf(c.glyph())))
                .append(Component.literal(" "))
                .append(c.displayName().withStyle(Style.EMPTY.withColor(c.color)))
                .withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(hover)));
    }

    /** Text in the icon font (white, so the icons keep their colours). */
    public static MutableComponent badge(String glyphs) {
        return Component.literal(glyphs).withStyle(Style.EMPTY.withFont(BADGE_FONT).withColor(ChatFormatting.WHITE)
                .withBold(false).withItalic(false));
    }

    /** The cane, the inhaler and some bandages, for the conditions that need them (only if missing). */
    public static void giveAids(ServerPlayer player, boolean onlyEssentials) {
        Picks picks = ModData.picks(player);
        List<ItemStack> aids = new ArrayList<>();
        if (picks.has(Condition.BLIND)) {
            aids.add(new ItemStack(ModItems.WHITE_CANE));
        }
        if (picks.has(Condition.ASTHMA)) {
            aids.add(new ItemStack(ModItems.INHALER));
        }
        if (picks.has(Condition.HEMOPHILIA) && !onlyEssentials) {
            aids.add(new ItemStack(ModItems.BANDAGE, 8));
        }
        if (picks.has(Condition.DIABETES)) {
            aids.add(new ItemStack(ModItems.INSULIN_PEN));
        }
        for (ItemStack stack : aids) {
            if (hasItem(player, stack.getItem())) {
                continue;
            }
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
    }

    private static boolean hasItem(ServerPlayer player, Item item) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }
}
