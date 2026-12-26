package com.soldi.game;

import com.soldi.Soldi;
import com.soldi.block.Counters;
import com.soldi.config.PriceList;
import com.soldi.economy.Expenses;
import com.soldi.economy.Reason;
import com.soldi.economy.Till;
import com.soldi.guide.Guide;
import com.soldi.item.BanknoteItem;
import com.soldi.item.ModItems;
import com.soldi.net.Fx;
import com.soldi.net.Net;
import com.soldi.server.Keeper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.portal.TeleportTransition;
import org.jspecify.annotations.Nullable;

/**
 * The match: it starts with one command (or from the remote), then runs by itself: the tax every few minutes,
 * who reaches zero goes to spectator, the last one left wins, or the richest when the dragon dies.
 */
public final class Match {
    private Match() {
    }

    private record Task(long at, Runnable run) {
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static long now;
    private static boolean syncNow;
    private static int syncTimer;
    private static int secondTimer;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Match::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TASKS.clear());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> joined(server, handler.getPlayer())));
    }

    /** Runs something in a while (forgotten when the match ends). */
    public static void later(int ticks, Runnable run) {
        TASKS.add(new Task(now + ticks, run));
    }

    public static void syncSoon() {
        syncNow = true;
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        now++;
        MatchData d = MatchData.get(server);
        Expenses.settle(server);
        if (d.running()) {
            if (++secondTimer >= 20) {
                secondTimer = 0;
                everySecond(server, d);
            }
            if (!d.paused && anybodyPlaying(server, d)) {
                d.elapsed++;
                runTasks();
                Directing.tick(server, d);
                d.changed();
            }
            checkWinner(server, d);
        }
        if (syncNow || ++syncTimer >= 40) {
            syncNow = false;
            syncTimer = 0;
            sync(server, d);
        }
    }

    private static void runTasks() {
        if (TASKS.isEmpty()) {
            return;
        }
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (t.at <= now) {
                due.add(t);
                it.remove();
            }
        }
        for (Task t : due) {
            t.run.run();
        }
    }

    private static boolean anybodyPlaying(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Wallet w = d.wallets.get(p.getUUID());
            if (w != null && !w.out) {
                return true;
            }
        }
        return false;
    }

    /** Who came in the middle of the match, who is away for too long. */
    private static void everySecond(MinecraftServer server, MatchData d) {
        PriceList list = PriceList.get();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Wallet w = d.wallets.get(p.getUUID());
            if (w != null) {
                w.away = 0;
                w.name = p.getGameProfile().name();
                continue;
            }
            if (!canPlay(p) || !p.isAlive()) {
                continue;
            }
            Wallet fresh = new Wallet(p.getUUID(), p.getGameProfile().name());
            fresh.mode = p.gameMode();
            Integer own = d.starts.remove(p.getUUID());
            d.wallets.put(p.getUUID(), fresh);
            if (list.latePlay || own != null) {
                fresh.start = own != null ? own : d.amount > 0 ? d.amount : list.startAmount;
                fresh.balance = fresh.start;
                Soldi.LOG.info("{} joins the match with {}", fresh.name, fresh.balance);
                Fx.to(p, Fx.START, fresh.balance, 0, "");
            } else {
                fresh.out = true;
                fresh.watcher = true;
                p.setGameMode(GameType.SPECTATOR);
                p.sendOverlayMessage(Component.translatable("soldi.msg.watcher"));
                Soldi.LOG.info("{} came during the match: he watches", fresh.name);
            }
            d.changed();
            syncSoon();
        }
        if (list.offlineMinutes > 0 && !d.paused) {
            for (Wallet w : d.alive()) {
                if (server.getPlayerList().getPlayer(w.id) == null) {
                    w.away += 20;
                    if (w.away >= list.offlineMinutes * 1200L) {
                        Soldi.LOG.info("{} has been away for {} minutes", w.name, list.offlineMinutes);
                        eliminate(server, w, null, null);
                    }
                }
            }
        }
    }

    public static boolean canPlay(ServerPlayer p) {
        return p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
    }

    // ------------------------------------------------------------------ start, stop, pause

    /** Starts the match with {@code amount} for everybody (0 = the file's). Returns what is wrong, or null. */
    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by, int amount) {
        MatchData d = MatchData.get(server);
        PriceList list = PriceList.get();
        if (d.running()) {
            return "C'è già una partita in corso: chiudila prima con /soldi ferma.";
        }
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Wallet old = d.wallets.get(p.getUUID());
            if (canPlay(p) || old != null && old.out) {
                players.add(p);
            }
        }
        if (players.isEmpty()) {
            return "Nessuno può giocare: serve almeno un giocatore in sopravvivenza (chi è in creativa o spettatore non gioca).";
        }
        if (d.phase == MatchData.Phase.FINISHED) {
            stop(server);
        }
        int each = amount > 0 ? amount : list.startAmount;
        TASKS.clear();
        d.phase = MatchData.Phase.RUNNING;
        d.paused = false;
        d.serial = d.serial + 1;
        d.elapsed = 0;
        d.taxes = 0;
        d.taxLeft = list.taxMinutes > 0.0 && (list.taxAmount > 0 || list.taxPercent > 0.0) ? (long) (list.taxMinutes * 1200.0) : -1;
        d.autoLeft = list.autoMinutes > 0.0 ? (long) (list.autoMinutes * 1200.0) : -1;
        Directing.clear(d);
        d.outs = 0;
        d.dragon = false;
        d.amount = each;
        d.wallets.clear();
        StringBuilder log = new StringBuilder();
        for (ServerPlayer p : players) {
            Wallet w = new Wallet(p.getUUID(), p.getGameProfile().name());
            w.mode = p.gameMode();
            w.start = d.starts.getOrDefault(p.getUUID(), each);
            w.balance = w.start;
            d.wallets.put(w.id, w);
            log.append(log.isEmpty() ? "" : ", ").append(w.name).append(" ").append(w.balance);
            if (list.freshAdvancements) {
                freshAdvancements(server, p);
            }
        }
        d.starts.clear();
        Guide.reset(server);
        Soldi.LOG.info("Match {} starts: {}", d.serial, log);
        if (by != null) {
            if (d.director == null) {
                d.director = by.getUUID();
                d.directorName = by.getGameProfile().name();
            }
            if (by.getUUID().equals(d.director)) {
                ModItems.giveRemote(by);
            }
        }
        if (list.counterAtStart) {
            ServerPlayer where = by != null && canPlay(by) ? by : players.get(0);
            Counters.nearStart(where);
        }
        d.changed();
        for (ServerPlayer p : players) {
            Fx.to(p, Fx.START, d.wallets.get(p.getUUID()).balance, 0, "");
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!d.wallets.containsKey(p.getUUID())) {
                Fx.to(p, Fx.START, 0, 0, "");
            }
        }
        sync(server, d);
        return null;
    }

    /** Every advancement of the game can be earned (and paid) again. */
    private static void freshAdvancements(MinecraftServer server, ServerPlayer p) {
        PlayerAdvancements mine = p.getAdvancements();
        for (AdvancementHolder h : server.getAdvancements().getAllAdvancements()) {
            if (h.value().display().isEmpty()) {
                continue;
            }
            AdvancementProgress progress = mine.getOrStartProgress(h);
            if (progress.hasProgress()) {
                List<String> done = new ArrayList<>();
                progress.getCompletedCriteria().forEach(done::add);
                for (String c : done) {
                    mine.revoke(h, c);
                }
            }
        }
    }

    /** Closes the match: no more expenses, who was out plays again. */
    public static @Nullable String stop(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE) {
            return "Non c'è nessuna partita.";
        }
        boolean running = d.running();
        d.phase = MatchData.Phase.IDLE;
        d.paused = false;
        Directing.clear(d);
        TASKS.clear();
        for (Wallet w : d.wallets.values()) {
            if (!w.out) {
                continue;
            }
            ServerPlayer p = server.getPlayerList().getPlayer(w.id);
            if (p != null) {
                backToPlay(p, w.mode);
            } else {
                d.restore.put(w.id, w.mode);
            }
        }
        d.wallets.clear();
        d.taxLeft = -1;
        d.autoLeft = -1;
        d.changed();
        Soldi.LOG.info("Match {} closed", d.serial);
        Fx.all(server, Fx.STOPPED, running ? 1 : 0, 0, "");
        sync(server, d);
        return null;
    }

    /** From spectator to his game mode, where he would respawn. */
    private static void backToPlay(ServerPlayer p, GameType mode) {
        if (!p.isSpectator()) {
            return;
        }
        p.setGameMode(mode == GameType.SPECTATOR ? GameType.SURVIVAL : mode);
        if (p.isAlive()) {
            TeleportTransition home = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
            p.teleport(home);
            p.resetFallDistance();
        }
        Keeper.giveBack(p);
    }

    public static @Nullable String pause(MinecraftServer server, boolean on) {
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return "Non c'è una partita in corso.";
        }
        if (d.paused != on) {
            d.paused = on;
            d.changed();
            Soldi.LOG.info("Match {}", on ? "paused" : "resumed");
            Fx.all(server, Fx.PAUSED, on ? 1 : 0, 0, "");
            syncSoon();
        }
        return null;
    }

    /** Who comes back after a match that ended without him. */
    private static void joined(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        GameType mode = d.restore.remove(p.getUUID());
        if (mode != null) {
            backToPlay(p, mode);
            d.changed();
        }
        syncSoon();
    }

    // ------------------------------------------------------------------ out, back in, the end

    /** {@code w} has nothing left; or has been away too long ({@code p} and {@code why} null); or the director puts him out ({@code why} null). */
    public static void eliminate(MinecraftServer server, Wallet w, @Nullable ServerPlayer p, @Nullable Reason why) {
        MatchData d = MatchData.get(server);
        if (w.out || !d.running()) {
            return;
        }
        w.out = true;
        w.balance = 0;
        w.outNumber = ++d.outs;
        d.changed();
        Soldi.LOG.info("{} is out ({}), {} still in", w.name, why == null ? "away" : why.id, d.alive().size());
        int left = d.alive().size();
        if (p != null) {
            if (canPlay(p)) {
                w.mode = p.gameMode();
            }
            if (p.isSleeping()) {
                p.stopSleepInBed(true, true);
            }
            p.closeContainer();
            Fx.near(p, Fx.BROKE_HERE, p.getId(), 0, "");
            if (PriceList.get().dropItems && p.isAlive()) {
                Keeper.stash(p);
                p.getInventory().dropAll();
            }
            p.setGameMode(GameType.SPECTATOR);
            Fx.to(p, Fx.YOU_ARE_OUT, why == null ? -1 : why.ordinal(), 0, "");
        }
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (other != p) {
                Fx.to(other, Fx.OUT, left, why != null ? why.ordinal() : p == null ? -1 : -2, w.id + "|" + w.name);
            }
        }
        server.getPlayerList().broadcastSystemMessage(Component.translatable(why != null ? "soldi.chat.out" : p == null ? "soldi.chat.out_away" : "soldi.chat.out_director",
                Component.literal(w.name), why == null ? Component.empty() : Component.translatable("soldi.reason." + why.id))
                .withStyle(net.minecraft.ChatFormatting.RED), false);
        syncSoon();
    }

    /** The director puts somebody back in. */
    public static @Nullable String readmit(MinecraftServer server, ServerPlayer p, int amount) {
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return "Non c'è una partita in corso.";
        }
        Wallet w = d.wallets.get(p.getUUID());
        if (w != null && !w.out) {
            return p.getGameProfile().name() + " è già in partita.";
        }
        if (w == null) {
            w = new Wallet(p.getUUID(), p.getGameProfile().name());
            w.mode = canPlay(p) ? p.gameMode() : GameType.SURVIVAL;
            d.wallets.put(w.id, w);
        }
        w.out = false;
        w.watcher = false;
        w.outNumber = 0;
        w.away = 0;
        w.balance = amount > 0 ? amount : d.amount;
        w.start = Math.max(w.start, w.balance);
        backToPlay(p, w.mode);
        d.changed();
        Soldi.LOG.info("{} is back in with {}", w.name, w.balance);
        Fx.to(p, Fx.START, w.balance, 0, "");
        syncSoon();
        return null;
    }

    private static void checkWinner(MinecraftServer server, MatchData d) {
        List<Wallet> alive = d.alive();
        if (alive.isEmpty()) {
            finish(server, d, List.of());
        } else if (alive.size() == 1 && d.players() > 1) {
            finish(server, d, alive);
        }
    }

    /** The dragon is dead: the richest of those still in wins (banknotes in the pocket count). */
    public static void dragonDead(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return;
        }
        Expenses.settle(server);
        List<Wallet> alive = d.alive();
        if (alive.isEmpty()) {
            return;
        }
        d.dragon = true;
        countCash(server, d);
        int best = 0;
        for (Wallet w : alive) {
            best = Math.max(best, w.total());
        }
        List<Wallet> winners = new ArrayList<>();
        for (Wallet w : alive) {
            if (w.total() == best) {
                winners.add(w);
            }
        }
        finish(server, d, winners);
    }

    private static void countCash(MinecraftServer server, MatchData d) {
        for (Wallet w : d.alive()) {
            ServerPlayer p = server.getPlayerList().getPlayer(w.id);
            if (p != null) {
                w.cash = BanknoteItem.count(p, d.serial);
            }
        }
    }

    private static void finish(MinecraftServer server, MatchData d, List<Wallet> winners) {
        countCash(server, d);
        d.phase = MatchData.Phase.FINISHED;
        Directing.clear(d);
        TASKS.clear();
        List<String> names = new ArrayList<>();
        for (Wallet w : winners) {
            w.winner = true;
            names.add(w.name);
        }
        d.changed();
        StringBuilder log = new StringBuilder();
        for (Wallet w : ranking(d)) {
            log.append(log.isEmpty() ? "" : ", ").append(w.name).append(" ").append(w.total()).append(w.out ? " (out " + w.outNumber + ")" : "")
                    .append(w.winner ? " (winner)" : "");
        }
        Soldi.LOG.info("Match {} is over{}: {}", d.serial, d.dragon ? " (the dragon is dead)" : "", log);
        sync(server, d);
        String who = String.join(" e ", names);
        Fx.all(server, winners.isEmpty() ? Fx.NOBODY : Fx.VICTORY, d.dragon ? 1 : 0, winners.isEmpty() ? 0 : winners.get(0).total(), who);
        if (!winners.isEmpty()) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable((d.dragon ? "soldi.chat.won_dragon" : "soldi.chat.won") + (names.size() > 1 ? ".many" : ""), who,
                    winners.get(0).total()).withStyle(net.minecraft.ChatFormatting.GOLD), false);
        }
    }

    /** From the winner to the first who went out. */
    public static List<Wallet> ranking(MatchData d) {
        List<Wallet> all = new ArrayList<>();
        for (Wallet w : d.wallets.values()) {
            if (!w.watcher) {
                all.add(w);
            }
        }
        all.sort(Comparator.comparing((Wallet w) -> !w.winner).thenComparing(w -> w.out).thenComparing(w -> -w.total()).thenComparing(w -> -w.outNumber));
        return all;
    }

    // ------------------------------------------------------------------ the clients

    public static void sync(MinecraftServer server, MatchData d) {
        List<Net.Entry> entries = new ArrayList<>();
        for (Wallet w : d.wallets.values()) {
            Reason worst = w.worst();
            entries.add(new Net.Entry(w.id, w.name, w.balance, w.cash, w.out, w.outNumber, server.getPlayerList().getPlayer(w.id) != null, w.winner,
                    w.watcher, w.start, w.earned, w.spent, worst == null ? -1 : worst.ordinal()));
        }
        PriceList list = PriceList.get();
        int nextTax = Math.max(0, list.taxAmount + list.taxGrowth * d.taxes);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.send(p, new Net.MatchState(d.phase.ordinal(), d.paused, d.serial, (int) d.elapsed, (int) d.taxLeft, (int) (list.taxMinutes * 1200.0),
                    nextTax, (float) list.taxPercent, d.eventName, d.eventIcon, (float) d.saleFactor, (float) d.costFactor, (int) d.eventLeft,
                    (int) d.eventTotal, d.directorName, p.getUUID().equals(d.director), d.dragon, list.nearlyBroke, entries));
        }
    }

    /** What the remote and the commands may do to one wallet. */
    public static @Nullable String give(MinecraftServer server, ServerPlayer p, int amount) {
        MatchData d = MatchData.get(server);
        if (d.phase != MatchData.Phase.RUNNING) {
            if (amount <= 0) {
                return "Prima della partita l'importo deve essere più di zero.";
            }
            d.starts.put(p.getUUID(), amount);
            d.changed();
            return null;
        }
        Wallet w = d.wallets.get(p.getUUID());
        if (w == null || w.out) {
            return p.getGameProfile().name() + " non è in partita (per farlo rientrare: /soldi riammetti " + p.getGameProfile().name() + ").";
        }
        if (amount > 0) {
            Till.give(p, Reason.DIRECTOR, amount, Component.translatable("soldi.receipt.director"));
        } else if (amount < 0) {
            Till.take(p, w, Reason.FINE, -amount, Component.translatable("soldi.receipt.fine"));
        }
        return null;
    }
}
