package com.soldi.game;

import com.soldi.Soldi;
import com.soldi.config.EventSpec;
import com.soldi.config.PriceList;
import com.soldi.economy.Reason;
import com.soldi.economy.Till;
import com.soldi.entity.Collector;
import com.soldi.item.BanknoteItem;
import com.soldi.net.Fx;
import com.soldi.net.Net;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What happens by itself or from the remote: the tax with its collector, the price events, lottery, payday, money rain. */
public final class Directing {
    private Directing() {
    }

    /** From the arrival of the collector to the money taken. */
    public static final int VISIT = 36;
    /** How long the lottery's strip runs before it stops on the winner. */
    public static final int LOTTERY_TICKS = 130;

    private static final RandomSource RANDOM = RandomSource.create();
    private static int visits;
    private static boolean lottery;
    private static String lastAuto = "";

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            visits = 0;
            lottery = false;
        });
    }

    public static void clear(MatchData d) {
        d.eventId = "";
        d.eventName = "";
        d.eventIcon = "";
        d.saleFactor = 1.0;
        d.costFactor = 1.0;
        d.eventLeft = 0;
        d.eventTotal = 0;
        visits = 0;
        lottery = false;
    }

    /** Every tick of the match that is not in pause. */
    static void tick(MinecraftServer server, MatchData d) {
        PriceList list = PriceList.get();
        // the tax
        if (d.taxLeft > 0) {
            d.taxLeft--;
            if (d.taxLeft == 200) {
                Fx.all(server, Fx.TAX_SOON, 10, 0, "");
            }
            if (d.taxLeft == 0) {
                int amount = Math.max(0, list.taxAmount + list.taxGrowth * d.taxes);
                d.taxes++;
                d.taxLeft = list.taxMinutes > 0.0 ? (long) (list.taxMinutes * 1200.0) : -1;
                tax(server, d, amount, list.taxPercent, "");
                Match.syncSoon();
            }
        } else if (d.taxLeft < 0 && list.taxMinutes > 0.0 && (list.taxAmount > 0 || list.taxPercent > 0.0)) {
            // turned on in the file during the match
            d.taxLeft = (long) (list.taxMinutes * 1200.0);
        }
        if (d.taxLeft > 0 && (list.taxMinutes <= 0.0 || d.taxLeft > list.taxMinutes * 1200.0)) {
            d.taxLeft = list.taxMinutes <= 0.0 ? -1 : (long) (list.taxMinutes * 1200.0);
        }
        // the prices of the event
        if (d.eventLeft > 0 && --d.eventLeft == 0) {
            String name = d.eventName;
            String icon = d.eventIcon;
            d.eventId = "";
            d.eventName = "";
            d.eventIcon = "";
            d.saleFactor = 1.0;
            d.costFactor = 1.0;
            Soldi.LOG.info("The event '{}' is over", name);
            Fx.all(server, Fx.EVENT_OVER, 0, 0, icon + "|" + name);
            Match.syncSoon();
        }
        // the events that start by themselves
        if (list.autoMinutes > 0.0 && !list.events.isEmpty()) {
            if (d.autoLeft <= 0) {
                d.autoLeft = (long) (list.autoMinutes * 1200.0);
            } else if (--d.autoLeft == 0) {
                d.autoLeft = (long) (list.autoMinutes * 1200.0);
                List<EventSpec> choices = new ArrayList<>(list.events);
                if (choices.size() > 1) {
                    choices.removeIf(e -> e.id().equals(lastAuto));
                }
                Collections.shuffle(choices, new java.util.Random(RANDOM.nextLong()));
                for (EventSpec e : choices) {
                    if (run(server, e) == null) {
                        lastAuto = e.id();
                        break;
                    }
                }
            }
        } else {
            d.autoLeft = -1;
        }
    }

    /** Those in the match who are online now. */
    public static List<ServerPlayer> online(MinecraftServer server, MatchData d) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Wallet w : d.alive()) {
            ServerPlayer p = server.getPlayerList().getPlayer(w.id);
            if (p != null) {
                out.add(p);
            }
        }
        return out;
    }

    /** Starts an event of the file. Returns what is wrong, or null. */
    public static @Nullable String run(MinecraftServer server, EventSpec e) {
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return "Non c'è una partita in corso.";
        }
        if (d.paused) {
            return "La partita è in pausa.";
        }
        List<ServerPlayer> players = online(server, d);
        if (players.isEmpty()) {
            return "Non c'è nessuno in partita.";
        }
        String error = switch (e.kind()) {
            case TASSA -> visits > 0 ? "L'esattore è già in giro." : null;
            case LOTTERIA -> lottery ? "C'è già una lotteria in corso." : null;
            case ROBIN -> players.size() < 2 ? "Servono almeno due giocatori." : null;
            default -> null;
        };
        if (error != null) {
            return error;
        }
        Soldi.LOG.info("Event '{}' ({})", e.name(), e.kind().id);
        switch (e.kind()) {
            case TASSA -> {
                Fx.all(server, Fx.EVENT, e.kind().ordinal(), 0, e.icon() + "|" + e.name());
                tax(server, d, e.amount(), e.percent(), e.name());
            }
            case PREZZI -> {
                d.eventId = e.id();
                d.eventName = e.name();
                d.eventIcon = e.icon();
                d.saleFactor = e.sale();
                d.costFactor = e.cost();
                d.eventLeft = e.ticks();
                d.eventTotal = e.ticks();
                Fx.all(server, Fx.EVENT, e.kind().ordinal(), 0, e.icon() + "|" + e.name());
            }
            case PAGA -> {
                Fx.all(server, Fx.EVENT, e.kind().ordinal(), 0, e.icon() + "|" + e.name());
                for (ServerPlayer p : players) {
                    Till.give(p, Reason.PAYDAY, e.amount(), Component.literal(e.name()));
                }
            }
            case LOTTERIA -> error = drawLottery(server, d, e, players);
            case PIOGGIA -> {
                Fx.all(server, Fx.EVENT, e.kind().ordinal(), 0, e.icon() + "|" + e.name());
                rain(server, d, e.amount(), e.ticks());
            }
            case ROBIN -> error = robin(server, d, e, players);
        }
        d.changed();
        Match.syncSoon();
        return error;
    }

    // ------------------------------------------------------------------ the tax

    /** The collector appears in front of everybody, asks, and takes the money: from the poorest to the richest. */
    private static void tax(MinecraftServer server, MatchData d, int amount, double percent, String name) {
        if (amount <= 0 && percent <= 0.0) {
            return;
        }
        visits++;
        Soldi.LOG.info("Tax of {} (+{}%)", amount, percent);
        Component what = name.isEmpty() ? Component.translatable("soldi.receipt.tax", d.taxes) : Component.literal(name);
        for (ServerPlayer p : online(server, d)) {
            if (p.isAlive() && !p.isSpectator()) {
                Collector.visit(p);
            }
        }
        Fx.all(server, Fx.TAX, amount, 0, "");
        Match.later(VISIT, () -> {
            visits = Math.max(0, visits - 1);
            List<Wallet> all = d.alive();
            all.sort(Comparator.comparingInt((Wallet w) -> w.balance));
            for (Wallet w : all) {
                if (d.players() > 1 && d.alive().size() <= 1) {
                    // everybody else is out: the last one does not pay, he won
                    break;
                }
                ServerPlayer p = server.getPlayerList().getPlayer(w.id);
                if (p == null || p.isSpectator() || p.isCreative()) {
                    continue;
                }
                int pay = amount + (int) Math.ceil(w.balance * percent / 100.0);
                if (pay > 0) {
                    boolean broke = Till.take(p, w, Reason.TAX, pay, what);
                    Collector.paid(p, broke);
                }
            }
        });
    }

    // ------------------------------------------------------------------ the lottery

    private static @Nullable String drawLottery(MinecraftServer server, MatchData d, EventSpec e, List<ServerPlayer> players) {
        List<ServerPlayer> in = new ArrayList<>();
        int pot = e.prize();
        for (ServerPlayer p : players) {
            Wallet w = d.wallets.get(p.getUUID());
            // who would be left with nothing does not buy the ticket
            if (w.balance > e.amount()) {
                in.add(p);
            }
        }
        if (in.isEmpty()) {
            return "Nessuno ha i soldi per il biglietto.";
        }
        List<UUID> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : in) {
            if (e.amount() > 0) {
                Till.take(p, d.wallets.get(p.getUUID()), Reason.TICKET, e.amount(), Component.translatable("soldi.receipt.ticket"));
                pot += e.amount();
            }
            ids.add(p.getUUID());
            names.add(p.getGameProfile().name());
        }
        int winner = RANDOM.nextInt(in.size());
        int prize = pot;
        lottery = true;
        Soldi.LOG.info("Lottery: {} players, {} euros, {} will win", in.size(), prize, names.get(winner));
        Net.sendAll(server, new Net.Lottery(ids, names, winner, prize, LOTTERY_TICKS, e.name()));
        UUID id = ids.get(winner);
        Match.later(LOTTERY_TICKS, () -> {
            lottery = false;
            Wallet w = d.wallets.get(id);
            if (w != null) {
                Till.give(server, w, Reason.LOTTERY, prize, Component.literal(e.name()));
                Fx.all(server, Fx.LOTTERY_WON, prize, 0, id + "|" + w.name);
            }
        });
        return null;
    }

    // ------------------------------------------------------------------ Robin Hood

    private static @Nullable String robin(MinecraftServer server, MatchData d, EventSpec e, List<ServerPlayer> players) {
        ServerPlayer rich = null;
        ServerPlayer poor = null;
        for (ServerPlayer p : players) {
            int b = d.wallets.get(p.getUUID()).balance;
            if (rich == null || b > d.wallets.get(rich.getUUID()).balance) {
                rich = p;
            }
            if (poor == null || b < d.wallets.get(poor.getUUID()).balance) {
                poor = p;
            }
        }
        if (rich == null || rich == poor) {
            return "Avete tutti gli stessi soldi.";
        }
        Wallet from = d.wallets.get(rich.getUUID());
        Wallet to = d.wallets.get(poor.getUUID());
        // never so much that the rich one becomes the poorest... or goes broke
        int amount = Math.min((int) Math.round(from.balance * e.percent() / 100.0), from.balance - 1);
        if (amount <= 0) {
            return "Il più ricco non ha abbastanza soldi.";
        }
        Fx.all(server, Fx.EVENT, e.kind().ordinal(), 0, e.icon() + "|" + e.name());
        Till.take(rich, from, Reason.ROBBED, amount, Component.translatable("soldi.receipt.robbed", to.name));
        Till.give(poor, Reason.ROBIN, amount, Component.translatable("soldi.receipt.robin", from.name));
        Fx.all(server, Fx.ROBIN, amount, 0, from.name + "|" + to.name);
        return null;
    }

    // ------------------------------------------------------------------ the money rain

    /** {@code total} euros in real banknotes, one after the other, around each player in turn. */
    private static void rain(MinecraftServer server, MatchData d, int total, int ticks) {
        List<Integer> notes = new ArrayList<>();
        int left = total;
        while (left > 0) {
            int v = left >= 10 && RANDOM.nextInt(6) == 0 ? 10 : left >= 5 && RANDOM.nextInt(3) == 0 ? 5 : 1;
            notes.add(v);
            left -= v;
        }
        Collections.shuffle(notes, new java.util.Random(RANDOM.nextLong()));
        int n = notes.size();
        for (int i = 0; i < n; i++) {
            int k = i;
            Match.later(20 + (int) ((long) ticks * i / Math.max(1, n)), () -> {
                List<ServerPlayer> players = online(server, d);
                players.removeIf(p -> !p.isAlive() || p.isSpectator());
                if (!players.isEmpty()) {
                    drop(players.get(k % players.size()), BanknoteItem.note(notes.get(k), d.serial));
                }
            });
        }
    }

    private static void drop(ServerPlayer p, ItemStack note) {
        ServerLevel level = p.level();
        double a = RANDOM.nextDouble() * Math.PI * 2.0;
        double r = 1.5 + RANDOM.nextDouble() * 5.0;
        double x = p.getX() + Math.cos(a) * r;
        double z = p.getZ() + Math.sin(a) * r;
        // as high as the sky allows, up to 9 blocks above his head
        int y = p.getBlockY() + 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            x = p.getX();
            z = p.getZ();
        }
        int top = y;
        for (int i = 0; i < 9; i++) {
            pos.set(x, top + 1, z);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                break;
            }
            top++;
        }
        ItemEntity item = new ItemEntity(level, x, top + 0.2, z, note);
        item.setDeltaMovement((RANDOM.nextDouble() - 0.5) * 0.06, -0.05, (RANDOM.nextDouble() - 0.5) * 0.06);
        item.setPickUpDelay(10);
        level.addFreshEntity(item);
        Fx.near(p, Fx.RAIN_NOTE, 0, 0, String.format(java.util.Locale.ROOT, "%.2f|%.2f|%.2f", x, top + 0.2, z));
    }
}
