package com.disabilities.server;

import com.disabilities.Disabilities;
import com.disabilities.compat.Letale;
import com.disabilities.condition.Condition;
import com.disabilities.condition.Deal;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.RerollClock;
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
 * 1.2.0: nobody chooses any more (game rule {@code disabilities:random}, on by default): everybody gets
 * {@code disabilities:per_player} (3) random conditions, and every {@code disabilities:reroll_minutes}
 * (10) minutes the whole hand is replaced by a new random one. The countdown runs only while somebody
 * is playing (and stops while Minecraft Letale holds the players still: the death, the waking up).
 * Everybody hears it, reads it in the chat and sees it: their own new cards on the screen, the icons
 * over the others' heads.
 */
public final class Reroll {
    private Reroll() {
    }

    /** What the user asked for: every 10 minutes. */
    public static final int DEFAULT_MINUTES = 10;

    public static final int MODE_OFF = 0;
    public static final int MODE_RUNNING = 1;
    public static final int MODE_PAUSED = 2;
    /** Someone is still choosing (chooser mode): the countdown waits for them. */
    public static final int MODE_CHOOSING = 3;
    /** Nobody with conditions is online. */
    public static final int MODE_NOBODY = 4;
    /** Minecraft Letale is holding the players still (death cinematic, waking up). */
    public static final int MODE_HELD = 5;

    /** How long the new icons stay over a player's head. */
    private static final int BUBBLE_TICKS = 110;

    private static final Random RANDOM = new Random();
    private static int lastMode = -1;
    private static int lastPeriod = -1;
    private static int sendIn;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Reroll::tick);
        // in single player the static fields outlive the world
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            lastMode = -1;
            lastPeriod = -1;
            sendIn = 0;
        });
    }

    /** Random mode: nobody chooses, the server deals. */
    public static boolean randomMode(MinecraftServer server) {
        return server.getGameRules().get(ModRules.RANDOM);
    }

    /** Ticks between two deals, 0 = never. */
    public static int period(MinecraftServer server) {
        int minutes = server.getGameRules().get(ModRules.REROLL_MINUTES);
        return minutes <= 0 ? 0 : minutes * 1200;
    }

    public static RerollClock clock(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(ModData.CLOCK, RerollClock.START);
    }

    private static void setClock(MinecraftServer server, RerollClock clock) {
        if (!clock.equals(clock(server))) {
            server.overworld().setAttached(ModData.CLOCK, clock);
        }
    }

    /** Ticks to the next deal (the full period if the clock was never started). */
    public static int left(MinecraftServer server) {
        int period = period(server);
        int left = clock(server).left();
        return left <= 0 || left > period ? period : left;
    }

    /** The players in the game: online, not spectators, with their conditions (an exempted player has none). */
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
        if (period(server) <= 0 || AllAtOnce.on(server)) {
            // never, or everybody already has everything (1.3.0)
            return MODE_OFF;
        }
        if (clock(server).paused()) {
            return MODE_PAUSED;
        }
        boolean held = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) {
                continue;
            }
            if (Chooser.isChoosing(p)) {
                return MODE_CHOOSING;
            }
            held |= Letale.holding(p);
        }
        if (players(server).isEmpty()) {
            return MODE_NOBODY;
        }
        long now = server.overworld().getGameTime();
        if (heldUntil - now > Letale.AFTER_HOLD) {
            // from another world (in single player the server stays in the same JVM): not ours
            heldUntil = 0L;
        }
        if (held) {
            // Letale lets the players go a little before its waking up ends on screen: wait for that too
            heldUntil = now + Letale.AFTER_HOLD;
        }
        return held || now < heldUntil ? MODE_HELD : MODE_RUNNING;
    }

    /** Until when the clock waits after Minecraft Letale let everybody go (game time). */
    private static long heldUntil;

    private static void tick(MinecraftServer server) {
        int period = period(server);
        RerollClock clock = clock(server);
        int left = left(server);
        int mode = mode(server);
        if (mode == MODE_RUNNING) {
            left--;
            if (left <= 0) {
                int round = clock.round() + 1;
                if (reroll(server, round)) {
                    clock = new RerollClock(period, clock.paused(), round);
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

    /** The next deal in {@code ticks}. */
    public static void setLeft(MinecraftServer server, int ticks) {
        setClock(server, clock(server).withLeft(Math.max(1, ticks)));
        sendIn = 0;
    }

    /** New conditions for everybody now (also from the command); the countdown starts again. False if nobody is playing. */
    public static boolean rerollNow(MinecraftServer server) {
        if (AllAtOnce.on(server)) {
            return false;
        }
        RerollClock clock = clock(server);
        int round = clock.round() + 1;
        if (!reroll(server, round)) {
            return false;
        }
        setClock(server, new RerollClock(period(server), clock.paused(), round));
        sendIn = 0;
        return true;
    }

    /** How many conditions this player gets: the rule in random mode, otherwise as many as they have. */
    public static int handSize(MinecraftServer server, long current) {
        if (randomMode(server) || current == 0) {
            return perPlayer(server);
        }
        return Mth.clamp(Long.bitCount(current), ModRules.minPicks(server), ModRules.maxPicks(server));
    }

    public static int perPlayer(MinecraftServer server) {
        return Mth.clamp(server.getGameRules().get(ModRules.PER_PLAYER), 1, Condition.MOST);
    }

    /**
     * A random hand for one player (when they join, or start again): none of the others' cards when
     * the "unique" rule is on and there are enough free ones, none of {@code avoid} if possible.
     */
    public static long randomHand(MinecraftServer server, ServerPlayer player, int size, long avoid) {
        boolean unique = server.getGameRules().get(ModRules.UNIQUE);
        long others = unique ? Chooser.taken(server).maskExcept(player.getUUID()) : 0L;
        long all = Condition.allMask();
        long[] tries = {all & ~others & ~avoid, all & ~others, all & ~avoid, all};
        for (long allowed : tries) {
            long hand = Condition.randomSet(allowed, size, RANDOM);
            if (hand != -1L && Long.bitCount(hand) == size) {
                return hand;
            }
        }
        return -1L;
    }

    /** Deals the new hands, applies them and tells everybody. */
    private static boolean reroll(MinecraftServer server, int round) {
        List<ServerPlayer> players = players(server);
        if (players.isEmpty()) {
            return false;
        }
        boolean unique = server.getGameRules().get(ModRules.UNIQUE);
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer p : players) {
            online.add(p.getUUID());
        }
        // the players who are offline (or watching) keep their cards: nobody else gets them
        long reserved = 0L;
        if (unique) {
            for (Map.Entry<UUID, Taken.Entry> e : Chooser.taken(server).entries().entrySet()) {
                if (!online.contains(e.getKey())) {
                    reserved |= e.getValue().mask();
                }
            }
        }
        int n = players.size();
        long[] current = new long[n];
        int[] sizes = new int[n];
        Map<Long, String> holder = new HashMap<>();
        for (int i = 0; i < n; i++) {
            ServerPlayer p = players.get(i);
            current[i] = ModData.picks(p).mask();
            sizes[i] = handSize(server, current[i]);
            for (Condition c : Picks.list(current[i])) {
                holder.putIfAbsent(c.bit(), p.getGameProfile().name());
            }
        }
        long[] next = Deal.deal(current, sizes, reserved, unique, RANDOM);

        // everyone's own cards on their screen, sent before the new conditions: the scene hides the corner
        // icons, so the new ones do not show up for a moment before it starts
        for (int i = 0; i < n; i++) {
            sendDealt(players.get(i), round, current[i], next[i], holder);
        }
        for (int i = 0; i < n; i++) {
            Chooser.deal(players.get(i), next[i]);
        }

        // chat: one line per player
        server.getPlayerList().broadcastSystemMessage(Component.empty()
                .append(Chooser.badge(String.valueOf(SWAP_GLYPH)))
                .append(Component.literal(" "))
                .append(Component.translatable("disabilities.reroll.announce", round).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)), false);
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < n; i++) {
            ServerPlayer p = players.get(i);
            server.getPlayerList().broadcastSystemMessage(Component.literal(" ").append(p.getDisplayName())
                    .append(Component.literal(": ").withStyle(ChatFormatting.GRAY)).append(names(next[i])), false);
            if (i > 0) {
                log.append(" | ");
            }
            log.append(p.getGameProfile().name()).append(':');
            List<Condition> list = Picks.list(next[i]);
            for (int k = 0; k < list.size(); k++) {
                log.append(k == 0 ? " " : ", ").append(list.get(k).command);
            }
        }
        Disabilities.LOGGER.info("New conditions, round {}: {}", round, log);

        // for the others: sound, colours and the icons over the head
        for (int i = 0; i < n; i++) {
            effects(players.get(i), next[i]);
        }
        return true;
    }

    /** The icon of the change in the chat (the two arrows of the badges font). */
    public static final char SWAP_GLYPH = '\uE300';

    /** The conditions in a hand, coloured and with what they do on hover, separated by commas. */
    public static MutableComponent names(long mask) {
        MutableComponent line = Component.empty();
        List<Condition> list = Picks.list(mask);
        for (int k = 0; k < list.size(); k++) {
            if (k > 0) {
                line.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
            }
            line.append(Chooser.describe(list.get(k)));
        }
        return line;
    }

    /** The cards scene on this player's screen ({@code round} 0 = the first ones, when they join). */
    public static void sendDealt(ServerPlayer player, int round, long before, long after, Map<Long, String> holder) {
        if (!ServerPlayNetworking.canSend(player, Net.Dealt.TYPE)) {
            return;
        }
        List<String> from = new ArrayList<>();
        for (Condition c : Picks.list(after)) {
            String name = holder == null ? null : holder.get(c.bit());
            from.add(name == null || name.equals(player.getGameProfile().name()) ? "" : name);
        }
        ServerPlayNetworking.send(player, new Net.Dealt(round, before, after, from));
    }

    /** What the others see and hear around a player whose cards changed. */
    static void effects(ServerPlayer player, long mask) {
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
        Ailments.bubble(player, Component.empty().append(Chooser.badge(SWAP_GLYPH + " " + glyphs)), BUBBLE_TICKS);
    }

    /** "9:41" */
    public static String time(int ticks) {
        int seconds = Math.max(0, (ticks + 19) / 20);
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }
}
