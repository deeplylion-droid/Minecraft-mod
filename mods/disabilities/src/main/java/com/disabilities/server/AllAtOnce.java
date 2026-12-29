package com.disabilities.server;

import com.disabilities.Disabilities;
import com.disabilities.condition.AllClock;
import com.disabilities.condition.AllHand;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.config.AllFile;
import com.disabilities.guide.Guide;
import com.disabilities.net.AllNet;
import com.disabilities.sound.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * "MINECRAFT MA ABBIAMO TUTTE LE DISABILITÀ" (1.3.0): everybody has every condition at once. Those that cannot go
 * together (dwarf and giant, blind and short-sighted, wheelchair and crutches...) take turns, all changing at the same
 * moment; at every death the player takes one off, for good. The other ways of getting conditions (the choice, the
 * random hands every ten minutes) wait until it is stopped.
 */
public final class AllAtOnce {
    private AllAtOnce() {
    }

    /** How long the new icons stay over a player's head. */
    private static final int BUBBLE_TICKS = 90;

    private static final Random RANDOM = new Random();
    /** Back in the world this tick (true = after a death): seen to at its end, when their data has been copied. */
    private static final Map<UUID, Boolean> BACK = new HashMap<>();
    private static int sendIn;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(AllAtOnce::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // in single player the static fields outlive the world
            BACK.clear();
            sendIn = 0;
        });
        ServerPlayNetworking.registerGlobalReceiver(AllNet.Remove.TYPE, (payload, context) ->
                remove(context.player(), Condition.byOrdinal(payload.condition())));
    }

    // ------------------------------------------------------------------ is it on?

    public static AllClock clock(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(ModData.ALL_CLOCK, AllClock.OFF);
    }

    private static void set(MinecraftServer server, AllClock clock) {
        if (!clock.equals(clock(server))) {
            server.overworld().setAttached(ModData.ALL_CLOCK, clock);
        }
    }

    public static boolean on(MinecraftServer server) {
        return clock(server).on();
    }

    /** This player is in the challenge. */
    public static boolean in(ServerPlayer player) {
        return ModData.hand(player).in();
    }

    /** Dead and back, with the list in front of the eyes: nothing can hurt them until they choose. */
    public static boolean choosing(ServerPlayer player) {
        AllHand h = ModData.hand(player);
        return h.in() && h.owed() > 0 && h.pool() != 0L;
    }

    private static List<ServerPlayer> players(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (in(p)) {
                out.add(p);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ start and stop

    /** Everything on everybody. Returns how many players. */
    public static int start(MinecraftServer server) {
        set(server, new AllClock(true, AllFile.get().turnTicks(), false, 0, 0L, clock(server).game() + 1));
        Guide.reset(server);
        int n = 0;
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (!p.isSpectator()) {
                deal(p);
                n++;
            }
        }
        sendIn = 0;
        Disabilities.LOGGER.info("Every disability at once: {} players, a turn every {} ticks", n, AllFile.get().turnTicks());
        return n;
    }

    /** All of them, on one player. */
    private static void deal(ServerPlayer player) {
        AllHand hand = AllHand.start(AllFile.get().left & Condition.allMask(), clock(player.level().getServer()).game());
        long active = hand.turn(RANDOM);
        player.setAttached(ModData.ALL_HAND, hand.counted(active));
        // everything starts from nothing: whatever the player had before is over
        Ailments.forget(player);
        player.setAttached(ModData.STATUS, com.disabilities.condition.Status.NONE);
        player.setAttached(ModData.SYMPTOMS, com.disabilities.condition.Symptoms.NONE);
        Chooser.swap(player, active);
        send(player, new AllNet.Scene(AllNet.START, active, hand.pool(), player.getUUID(), "", hand.left()));
        player.level().playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SHUFFLE, SoundSource.PLAYERS, 1.0F, 0.8F);
        Disabilities.LOGGER.info("{} has all {} of them, at work: {}", player.getGameProfile().name(), hand.left(), names(active));
    }

    /** It is over: nobody has anything any more. Returns how many players had something. */
    public static int stop(MinecraftServer server) {
        set(server, new AllClock(false, 0, false, 0, 0L, clock(server).game()));
        BACK.clear();
        int n = 0;
        for (ServerPlayer p : players(server)) {
            release(p);
            send(p, new AllNet.Scene(AllNet.STOP, 0L, 0L, p.getUUID(), "", 0));
            n++;
        }
        broadcast(server, state(server));
        Guide.update(server, true);
        Disabilities.LOGGER.info("Every disability at once: stopped");
        return n;
    }

    private static void release(ServerPlayer player) {
        player.setAttached(ModData.ALL_HAND, AllHand.NONE);
        Chooser.clear(player, false);
    }

    /**
     * A player joined and their client is ready. True if the challenge looks after them (the ordinary choice does not
     * open).
     */
    public static boolean ready(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (!on(server)) {
            if (in(player)) {
                // it ended while they were away
                release(player);
            }
            return false;
        }
        send(player, state(server));
        Guide.sendTo(player);
        if (!in(player) || ModData.hand(player).game() != clock(server).game()) {
            deal(player);
        } else {
            Chooser.swap(player, ModData.picks(player).mask());
            if (choosing(player)) {
                open(player);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ the turns

    private static void tick(MinecraftServer server) {
        AllClock c = clock(server);
        if (!c.on()) {
            BACK.clear();
            return;
        }
        if (!BACK.isEmpty()) {
            Map<UUID, Boolean> now = new HashMap<>(BACK);
            BACK.clear();
            for (Map.Entry<UUID, Boolean> e : now.entrySet()) {
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null && in(p)) {
                    back(p, e.getValue());
                }
            }
        }
        boolean playing = false;
        for (ServerPlayer p : players(server)) {
            playing |= !p.isSpectator();
        }
        if (playing && !c.paused()) {
            int left = Math.min(c.left(), AllFile.get().turnTicks()) - 1;
            int turn = c.turn();
            if (left <= 0) {
                left = AllFile.get().turnTicks();
                turn++;
                turn(server, turn);
                sendIn = 0;
            }
            set(server, new AllClock(true, left, false, turn, c.time() + 1, c.game()));
        }
        if (--sendIn <= 0) {
            sendIn = 20;
            broadcast(server, state(server));
        }
    }

    /** Those that wait come to work, those that kept them out go to rest. */
    private static void turn(MinecraftServer server, int n) {
        for (ServerPlayer p : players(server)) {
            AllHand hand = ModData.hand(p);
            long before = ModData.picks(p).mask();
            long after = hand.turn(RANDOM);
            p.setAttached(ModData.ALL_HAND, hand.counted(after));
            if (after == before) {
                continue;
            }
            change(p, before, after);
            Disabilities.LOGGER.info("Turn {}, {}: out {}, in {}", n, p.getGameProfile().name(), names(before & ~after), names(after & ~before));
        }
    }

    private static void change(ServerPlayer p, long before, long after) {
        Chooser.swap(p, after);
        long in = after & ~before;
        send(p, new AllNet.Scene(AllNet.TURN, before & ~after, in, p.getUUID(), "", 0));
        p.level().playSound(p, p.getX(), p.getY(), p.getZ(), ModSounds.SHUFFLE_SHORT, SoundSource.PLAYERS, 0.8F, 1.0F);
        StringBuilder glyphs = new StringBuilder();
        for (Condition c : Picks.list(in)) {
            glyphs.append(c.glyph());
        }
        if (!glyphs.isEmpty()) {
            Ailments.bubble(p, Component.empty().append(Chooser.badge(Reroll.SWAP_GLYPH + " " + glyphs)), BUBBLE_TICKS);
        }
    }

    /** The next turn in {@code ticks} (1 = now). */
    public static void setLeft(MinecraftServer server, int ticks) {
        AllClock c = clock(server);
        set(server, new AllClock(c.on(), Math.max(1, ticks), c.paused(), c.turn(), c.time(), c.game()));
        sendIn = 0;
    }

    public static void pause(MinecraftServer server, boolean paused) {
        AllClock c = clock(server);
        set(server, new AllClock(c.on(), c.left(), paused, c.turn(), c.time(), c.game()));
        sendIn = 0;
    }

    // ------------------------------------------------------------------ dead: one less

    /** A player is back in the world (after a death, or out of the End). */
    public static void respawned(ServerPlayer player, boolean died) {
        BACK.merge(player.getUUID(), died, Boolean::logicalOr);
    }

    private static void back(ServerPlayer player, boolean died) {
        Body.refresh(player);
        if (!died) {
            return;
        }
        Chooser.giveAids(player, false);
        AllHand hand = ModData.hand(player);
        player.setAttached(ModData.ALL_HAND, hand.died(AllFile.get().perDeath));
        if (choosing(player)) {
            open(player);
        }
    }

    private static void open(ServerPlayer player) {
        send(player, new AllNet.OpenRemoval(ModData.hand(player).owed()));
    }

    /** The player's choice (from the screen). */
    private static void remove(ServerPlayer player, Condition c) {
        if (!choosing(player) || c == null || (ModData.hand(player).pool() & c.bit()) == 0L) {
            if (choosing(player)) {
                open(player);
            }
            return;
        }
        takeOff(player, c);
        if (choosing(player)) {
            open(player);
        }
    }

    /** {@code c} goes away for good; whatever only it was keeping out comes to work at once. */
    public static void takeOff(ServerPlayer player, Condition c) {
        MinecraftServer server = player.level().getServer();
        AllHand hand = ModData.hand(player).without(c);
        long before = ModData.picks(player).mask();
        long after = hand.refill(before, RANDOM);
        player.setAttached(ModData.ALL_HAND, hand);
        Chooser.swap(player, after);
        long came = after & ~before;
        if (came != 0L) {
            send(player, new AllNet.Scene(AllNet.TURN, before & ~after & ~c.bit(), came, player.getUUID(), "", 0));
        }
        String name = player.getGameProfile().name();
        broadcast(server, new AllNet.Scene(AllNet.REMOVED, hand.left(), 0L, player.getUUID(), name, c.ordinal()));
        server.getPlayerList().broadcastSystemMessage(Component.translatable(hand.left() == 1 ? "disabilities.all.removed.one" : "disabilities.all.removed",
                Component.literal(name).withStyle(ChatFormatting.WHITE), Chooser.describe(c), hand.left()).withStyle(ChatFormatting.GRAY), false);
        Disabilities.LOGGER.info("{} got rid of {}: {} left", name, c.command, hand.left());
        if (hand.pool() == 0L) {
            broadcast(server, new AllNet.Scene(AllNet.HEALED, 0L, 0L, player.getUUID(), name, 0));
            server.getPlayerList().broadcastSystemMessage(Component.translatable("disabilities.all.healed", name)
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        }
    }

    /** From the command: puts one back. */
    public static void putBack(ServerPlayer player, Condition c) {
        AllHand hand = ModData.hand(player).with(c);
        player.setAttached(ModData.ALL_HAND, hand);
        long before = ModData.picks(player).mask();
        long after = hand.refill(before, RANDOM);
        if (after != before) {
            change(player, before, after);
        }
    }

    // ------------------------------------------------------------------ the dragon

    /** The dragon is dead: the clock stops, everybody sees how they got there. */
    public static void dragonDead(MinecraftServer server) {
        AllClock c = clock(server);
        if (!c.on()) {
            return;
        }
        set(server, new AllClock(true, c.left(), true, c.turn(), c.time(), c.game()));
        List<AllNet.Row> rows = new ArrayList<>();
        for (ServerPlayer p : players(server)) {
            AllHand h = ModData.hand(p);
            rows.add(new AllNet.Row(p.getUUID(), p.getGameProfile().name(), h.left(), h.deaths()));
        }
        rows.sort((a, b) -> b.left() - a.left());
        broadcast(server, new AllNet.End(c.time(), rows));
        broadcast(server, state(server));
        Disabilities.LOGGER.info("The dragon is dead after {} ticks with every disability", c.time());
    }

    // ------------------------------------------------------------------ the file

    public static void fileChanged(MinecraftServer server) {
        for (String problem : AllFile.get().problems) {
            tellOperators(server, "⚠ tutte.json: " + problem);
        }
        if (!on(server)) {
            return;
        }
        for (ServerPlayer p : players(server)) {
            AllHand hand = ModData.hand(p);
            long out = AllFile.get().left & hand.pool();
            if (out != 0L) {
                p.setAttached(ModData.ALL_HAND, hand.withoutAll(out));
                Chooser.swap(p, ModData.hand(p).refill(ModData.picks(p).mask(), RANDOM));
            }
            Body.refresh(p);
        }
        Guide.update(server, true);
        sendIn = 0;
    }

    private static void tellOperators(MinecraftServer server, String text) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
                p.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    // ------------------------------------------------------------------ packets

    private static AllNet.State state(MinecraftServer server) {
        AllClock c = clock(server);
        return new AllNet.State(c.on(), c.paused(), c.left(), AllFile.get().turnTicks(), c.turn(), c.time());
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    private static void broadcast(MinecraftServer server, CustomPacketPayload payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            send(p, payload);
        }
    }

    public static String names(long mask) {
        List<String> out = new ArrayList<>();
        for (Condition c : Picks.list(mask)) {
            out.add(c.command);
        }
        return out.isEmpty() ? "-" : String.join(", ", out);
    }
}
