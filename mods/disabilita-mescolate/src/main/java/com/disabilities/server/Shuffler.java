package com.disabilities.server;

import com.disabilities.Disabilities;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Shuffle;
import com.disabilities.condition.ShuffleClock;
import com.disabilities.condition.Taken;
import com.disabilities.net.Net;
import com.disabilities.sound.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Disabilità Mescolate: every {@code disabilities:shuffle_seconds} (3 minutes) the conditions change
 * hands. The countdown runs only while somebody is playing and nobody is still choosing; at zero
 * {@link Shuffle#deal} gives everybody a whole new hand, mostly the other players' cards, and everybody
 * hears it, sees it in chat, on their own screen (the cards) and over the others' heads.
 */
public final class Shuffler {
    private Shuffler() {
    }

    /** What the user asked for: every 3 minutes. */
    public static final int DEFAULT_SECONDS = 180;
    /** Shortest time between two shuffles (the big countdown alone takes 10 seconds). */
    public static final int MIN_SECONDS = 15;

    public static final int MODE_OFF = 0;
    public static final int MODE_RUNNING = 1;
    public static final int MODE_PAUSED = 2;
    /** Someone is still choosing: the countdown waits for them. */
    public static final int MODE_CHOOSING = 3;
    /** Nobody with conditions is online. */
    public static final int MODE_NOBODY = 4;

    /** How long the new icons stay over a player's head. */
    private static final int BUBBLE_TICKS = 110;

    private static final Random RANDOM = new Random();
    private static int lastMode = -1;
    private static int lastPeriod = -1;
    private static int sendIn;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Shuffler::tick);
        // in single player the static fields outlive the world
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            lastMode = -1;
            lastPeriod = -1;
            sendIn = 0;
        });
    }

    /** Ticks between two shuffles, 0 = off. */
    public static int period(MinecraftServer server) {
        int seconds = server.getGameRules().get(ModRules.SHUFFLE_SECONDS);
        return seconds <= 0 ? 0 : Math.max(MIN_SECONDS, seconds) * 20;
    }

    public static ShuffleClock clock(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(ModData.CLOCK, ShuffleClock.START);
    }

    private static void setClock(MinecraftServer server, ShuffleClock clock) {
        if (!clock.equals(clock(server))) {
            server.overworld().setAttached(ModData.CLOCK, clock);
        }
    }

    /** Ticks to the next shuffle (the full period if the clock was never started). */
    public static int left(MinecraftServer server) {
        int period = period(server);
        int left = clock(server).left();
        return left <= 0 || left > period ? period : left;
    }

    /** The players in the game: online, not spectators, with their conditions chosen (an exempted player has none). */
    public static List<ServerPlayer> players(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Picks picks = ModData.picks(p);
            if (!p.isSpectator() && picks.settled() && !picks.isEmpty()) {
                out.add(p);
            }
        }
        return out;
    }

    public static int mode(MinecraftServer server) {
        if (period(server) <= 0) {
            return MODE_OFF;
        }
        if (clock(server).paused()) {
            return MODE_PAUSED;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isSpectator() && Chooser.isChoosing(p)) {
                return MODE_CHOOSING;
            }
        }
        if (players(server).isEmpty()) {
            return MODE_NOBODY;
        }
        return MODE_RUNNING;
    }

    private static void tick(MinecraftServer server) {
        int period = period(server);
        ShuffleClock clock = clock(server);
        int left = left(server);
        int mode = mode(server);
        if (mode == MODE_RUNNING) {
            left--;
            if (left <= 0) {
                int round = clock.round() + 1;
                if (shuffle(server, round)) {
                    clock = new ShuffleClock(period, clock.paused(), round);
                }
                left = period;
                sendIn = 0;
            }
        }
        setClock(server, clock.withLeft(left));
        if (--sendIn <= 0 || mode != lastMode || period != lastPeriod) {
            broadcast(server, new Net.Countdown(left, period, mode, clock(server).round()));
            sendIn = 20;
            lastMode = mode;
            lastPeriod = period;
        }
    }

    private static void broadcast(MinecraftServer server, Net.Countdown payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, Net.Countdown.TYPE)) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** The countdown right now, to one player (when they join). */
    public static void sendTo(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (ServerPlayNetworking.canSend(player, Net.Countdown.TYPE)) {
            ServerPlayNetworking.send(player, new Net.Countdown(left(server), period(server), mode(server), clock(server).round()));
        }
    }

    public static void pause(MinecraftServer server, boolean paused) {
        setClock(server, clock(server).withLeft(left(server)).withPaused(paused));
        sendIn = 0;
    }

    /** The next shuffle in {@code ticks}. */
    public static void setLeft(MinecraftServer server, int ticks) {
        setClock(server, clock(server).withLeft(Math.max(1, ticks)));
        sendIn = 0;
    }

    /** Shuffles now (also from the command); the countdown starts again. False if nobody is playing. */
    public static boolean shuffleNow(MinecraftServer server) {
        ShuffleClock clock = clock(server);
        int round = clock.round() + 1;
        if (!shuffle(server, round)) {
            return false;
        }
        setClock(server, new ShuffleClock(period(server), clock.paused(), round));
        sendIn = 0;
        return true;
    }

    /** Deals the new hands, applies them and tells everybody. */
    private static boolean shuffle(MinecraftServer server, int round) {
        List<ServerPlayer> players = players(server);
        if (players.isEmpty()) {
            return false;
        }
        boolean unique = server.getGameRules().get(ModRules.UNIQUE);
        int min = ModRules.minPicks(server);
        int max = ModRules.maxPicks(server);
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer p : players) {
            online.add(p.getUUID());
        }
        // the players who are offline (or watching) keep their cards: nobody else gets them
        int reserved = 0;
        if (unique) {
            for (Map.Entry<UUID, Taken.Entry> e : Chooser.taken(server).entries().entrySet()) {
                if (!online.contains(e.getKey())) {
                    reserved |= e.getValue().mask();
                }
            }
        }
        int n = players.size();
        Shuffle.Hand[] hands = new Shuffle.Hand[n];
        Map<Integer, String> holder = new HashMap<>();
        for (int i = 0; i < n; i++) {
            ServerPlayer p = players.get(i);
            int current = ModData.picks(p).mask();
            int previous = p.getAttachedOrElse(ModData.PREVIOUS, Picks.NONE).mask();
            hands[i] = new Shuffle.Hand(current, previous, Mth.clamp(Integer.bitCount(current), min, max));
            for (Condition c : Picks.list(current)) {
                holder.putIfAbsent(c.bit(), p.getGameProfile().name());
            }
        }
        int[] next = Shuffle.deal(hands, reserved, unique, RANDOM);

        // everyone's own cards on their screen, sent before the new conditions: the scene hides the corner
        // icons, so the new ones do not show up for a moment before it starts
        for (int i = 0; i < n; i++) {
            ServerPlayer p = players.get(i);
            List<String> from = new ArrayList<>();
            for (Condition c : Picks.list(next[i])) {
                String name = holder.get(c.bit());
                from.add(name == null || name.equals(p.getGameProfile().name()) ? "" : name);
            }
            if (ServerPlayNetworking.canSend(p, Net.Shuffled.TYPE)) {
                ServerPlayNetworking.send(p, new Net.Shuffled(round, hands[i].current(), next[i], from));
            }
        }
        for (int i = 0; i < n; i++) {
            players.get(i).setAttached(ModData.PREVIOUS, new Picks(hands[i].current(), true));
        }
        for (int i = 0; i < n; i++) {
            Chooser.deal(players.get(i), next[i]);
        }

        // chat: one line per player
        server.getPlayerList().broadcastSystemMessage(Component.empty()
                .append(Chooser.badge(""))
                .append(Component.literal(" "))
                .append(Component.translatable("disabilities.shuffle.announce", round).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)), false);
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < n; i++) {
            ServerPlayer p = players.get(i);
            MutableComponent line = Component.literal(" ").append(p.getDisplayName()).append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
            List<Condition> list = Picks.list(next[i]);
            for (int k = 0; k < list.size(); k++) {
                if (k > 0) {
                    line.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
                }
                line.append(Chooser.describe(list.get(k)));
            }
            server.getPlayerList().broadcastSystemMessage(line, false);
            if (i > 0) {
                log.append(" | ");
            }
            log.append(p.getGameProfile().name()).append(':');
            for (int k = 0; k < list.size(); k++) {
                log.append(k == 0 ? " " : ", ").append(list.get(k).command);
            }
        }
        Disabilities.LOGGER.info("Shuffle {}: {}", round, log);

        // for the others: sound, colours and the icons over the head
        for (int i = 0; i < n; i++) {
            effects(players.get(i), next[i]);
        }
        return true;
    }

    /** What the others see and hear around a player whose cards changed. */
    private static void effects(ServerPlayer player, int mask) {
        ServerLevel level = player.level();
        // the player hears their own (closer) sound on their client
        level.playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SHUFFLE, SoundSource.PLAYERS, 1.2F, 1.0F);
        List<Condition> list = Picks.list(mask);
        double h = player.getBbHeight();
        for (ServerPlayer other : level.players()) {
            if (other == player) {
                // particles in front of the eyes turn into huge squares: only the others see them
                continue;
            }
            for (int k = 0; k < list.size(); k++) {
                DustParticleOptions dust = new DustParticleOptions(list.get(k).color, 1.6F);
                for (int j = 0; j < 12; j++) {
                    double a = (j / 12.0 + k / (double) list.size() / 12.0) * Math.PI * 2.0;
                    double y = player.getY() + h * (0.15 + 0.3 * k);
                    level.sendParticles(other, dust, false, false, player.getX() + Math.cos(a) * 0.8, y, player.getZ() + Math.sin(a) * 0.8,
                            1, 0.05, 0.05, 0.05, 0.0);
                }
            }
            level.sendParticles(other, ParticleTypes.ENCHANT, false, false, player.getX(), player.getY() + h * 0.6, player.getZ(),
                    30, 0.4, h * 0.3, 0.4, 0.6);
        }
        // the new icons over the head for a few seconds
        StringBuilder glyphs = new StringBuilder();
        for (Condition c : list) {
            glyphs.append(c.glyph());
        }
        Ailments.bubble(player, Component.empty().append(Chooser.badge(" " + glyphs)), BUBBLE_TICKS);
    }

    /** "2:41" */
    public static String time(int ticks) {
        int seconds = Math.max(0, (ticks + 19) / 20);
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }
}
