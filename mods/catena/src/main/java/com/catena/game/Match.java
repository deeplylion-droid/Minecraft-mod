package com.catena.game;

import com.catena.Catena;
import com.catena.ModSounds;
import com.catena.chain.Chains;
import com.catena.chain.SharedDeath;
import com.catena.chain.Tether;
import com.catena.chain.Yank;
import com.catena.config.Settings;
import com.catena.data.ModData;
import com.catena.data.PlayerState;
import com.catena.guide.Guide;
import com.catena.mishap.Mishaps;
import com.catena.net.Fx;
import com.catena.net.Net;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.portal.TeleportTransition;
import org.jspecify.annotations.Nullable;

/**
 * The race: the couples are made by hand or drawn, the chains close, and everything goes on by itself until a couple
 * kills the dragon: then its shackles open, and the others stay chained until /catena ferma.
 */
public final class Match {
    private Match() {
    }

    /** Ticks each couple takes in the draw, and before the chains close at the end. */
    public static final int DRAW_EACH = 56;
    public static final int DRAW_END = 40;

    private static boolean syncNow;
    private static int syncTimer;
    private static int second;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Match::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Tether.reset();
            Yank.reset();
            SharedDeath.reset();
            Chains.reset();
            Mishaps.reset();
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof EnderDragon dragon && source.getEntity() instanceof ServerPlayer p && taken > 0.0F) {
                Member m = MatchData.get(dragon.level().getServer()).member(p.getUUID());
                if (m != null) {
                    m.dragon += taken;
                }
            }
        });
    }

    public static void syncSoon() {
        syncNow = true;
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        try {
            if (d.phase == MatchData.Phase.DRAW) {
                if (--d.draw <= 0) {
                    begin(server, d);
                }
                d.changed();
            }
            Tether.tick(server);
            SharedDeath.tick(server);
            if (d.running() && !d.paused && anybody(server, d)) {
                d.elapsed++;
                Mishaps.tick(server, d);
                d.changed();
            }
            if (++second >= 20) {
                second = 0;
                everySecond(server, d);
            }
        } catch (RuntimeException e) {
            Catena.LOG.error("The race stumbled", e);
        }
        Chains.sync(server);
        if (syncNow || ++syncTimer >= 40) {
            syncNow = false;
            syncTimer = 0;
            sync(server, d);
        }
    }

    private static boolean anybody(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (d.coupleOf(p.getUUID()) != null) {
                return true;
            }
        }
        return false;
    }

    private static void everySecond(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Member m = d.member(p.getUUID());
            if (m != null) {
                m.name = p.getGameProfile().name();
            } else if (d.running() && canPlay(p) && p.isAlive() && !d.watchers.containsKey(p.getUUID())) {
                late(server, d, p);
            }
        }
        SharedDeath.shareBeds(server);
        Mishaps.everySecond(server, d);
    }

    public static boolean canPlay(ServerPlayer p) {
        return p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
    }

    /** Somebody in the middle of the race without a couple. */
    private static void late(MinecraftServer server, MatchData d, ServerPlayer p) {
        if (Settings.get().latePlay && !d.couples.isEmpty()) {
            Couple last = null;
            for (Couple c : d.couples) {
                if (!c.winner && (last == null || c.members.size() < last.members.size() || c.members.size() == last.members.size() && c.current < last.current)) {
                    last = c;
                }
            }
            if (last != null) {
                last.members.add(new Member(p.getUUID(), p.getGameProfile().name()));
                Catena.LOG.info("{} arrived late: chained to {}", p.getGameProfile().name(), last.people());
                for (Member m : last.members) {
                    ServerPlayer mate = Chains.player(server, m.id);
                    if (mate != null && mate != p && mate.isAlive()) {
                        Tether.bring(p, mate);
                        break;
                    }
                }
                Fx.to(p, Fx.LATE, last.id + 1, 0, last.people());
                Guide.updateAll(server, true);
                d.changed();
                syncSoon();
                return;
            }
        }
        d.watchers.put(p.getUUID(), p.gameMode());
        p.setGameMode(GameType.SPECTATOR);
        Fx.to(p, Fx.LATE, 0, 0, "");
        Catena.LOG.info("{} arrived late: he watches", p.getGameProfile().name());
        d.changed();
    }

    // ------------------------------------------------------------------ the couples

    /** Puts players together (before the race: for when it starts; during the race: at once). Returns what is wrong, or null. */
    public static @Nullable String pair(MinecraftServer server, List<ServerPlayer> players) {
        MatchData d = MatchData.get(server);
        List<ServerPlayer> who = new ArrayList<>(new java.util.LinkedHashSet<>(players));
        if (who.size() < 2) {
            return "Una coppia vuole due giocatori diversi.";
        }
        if (d.phase == MatchData.Phase.DRAW) {
            return "Stiamo estraendo le coppie: aspetta un attimo.";
        }
        if (!d.running()) {
            for (ServerPlayer p : who) {
                d.prepared.removeIf(one -> one.containsKey(p.getUUID()));
            }
            Map<UUID, String> one = new LinkedHashMap<>();
            for (ServerPlayer p : who) {
                one.put(p.getUUID(), p.getGameProfile().name());
            }
            d.prepared.add(one);
            d.changed();
            return null;
        }
        // in the middle of the race: out of their old couples, and as far as the last of these
        Mishaps.stop(server, d, false);
        Couple from = null;
        for (ServerPlayer p : who) {
            Couple c = d.coupleOf(p.getUUID());
            if (c != null) {
                if (from == null || c.journey.done() < from.journey.done()) {
                    from = c;
                }
                c.members.removeIf(m -> m.id.equals(p.getUUID()));
            }
        }
        int id = 0;
        boolean taken = true;
        while (taken) {
            taken = false;
            for (Couple c : d.couples) {
                if (c.id == id && !c.members.isEmpty()) {
                    taken = true;
                    id++;
                    break;
                }
            }
        }
        d.couples.removeIf(c -> c.members.isEmpty());
        Couple fresh = new Couple(id);
        fresh.chosen = true;
        if (from != null) {
            fresh.journey = from.journey;
        }
        for (ServerPlayer p : who) {
            backToPlay(d, p);
            fresh.members.add(new Member(p.getUUID(), p.getGameProfile().name()));
        }
        d.couples.add(fresh);
        gather(server, d);
        Guide.updateAll(server, true);
        d.changed();
        syncSoon();
        return null;
    }

    /** Takes a player out of his couple. */
    public static @Nullable String loose(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        if (!d.chained() && d.phase == MatchData.Phase.IDLE) {
            boolean had = d.prepared.removeIf(one -> one.containsKey(p.getUUID()));
            d.changed();
            return had ? null : p.getGameProfile().name() + " non è in nessuna coppia.";
        }
        Couple c = d.coupleOf(p.getUUID());
        if (c == null) {
            return p.getGameProfile().name() + " non è in nessuna coppia.";
        }
        Mishaps.stop(server, d, false);
        c.members.removeIf(m -> m.id.equals(p.getUUID()));
        if (c.members.isEmpty()) {
            d.couples.remove(c);
        }
        // he is not taken as somebody who arrived late
        d.watchers.put(p.getUUID(), p.gameMode());
        ModData.set(p, PlayerState.NONE);
        d.changed();
        Guide.sendTo(p);
        syncSoon();
        return null;
    }

    // ------------------------------------------------------------------ start and stop

    /** Starts the race: the couples of /catena coppia, and everybody else drawn. Returns what is wrong, or null. */
    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.RUNNING || d.phase == MatchData.Phase.DRAW) {
            return "La gara è già in corso: chiudila prima con /catena ferma.";
        }
        if (d.phase == MatchData.Phase.FINISHED) {
            stop(server);
        }
        List<ServerPlayer> free = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (canPlay(p)) {
                free.add(p);
            }
        }
        List<List<ServerPlayer>> groups = new ArrayList<>();
        List<Boolean> chosen = new ArrayList<>();
        for (Map<UUID, String> one : d.prepared) {
            List<ServerPlayer> here = new ArrayList<>();
            for (UUID id : one.keySet()) {
                ServerPlayer p = Chains.player(server, id);
                if (p != null && free.remove(p)) {
                    here.add(p);
                }
            }
            if (here.size() > 1) {
                groups.add(here);
                chosen.add(true);
            } else {
                free.addAll(here);
            }
        }
        Collections.shuffle(free, new Random());
        List<ServerPlayer> pair = new ArrayList<>();
        for (ServerPlayer p : free) {
            pair.add(p);
            if (pair.size() == 2) {
                groups.add(pair);
                chosen.add(false);
                pair = new ArrayList<>();
            }
        }
        if (!pair.isEmpty()) {
            if (groups.isEmpty()) {
                return "Servono almeno due giocatori in sopravvivenza (chi è in creativa o spettatore non conta).";
            }
            // an odd number: a chain of three
            int at = groups.size() - 1;
            groups.get(at).add(pair.get(0));
            chosen.set(at, false);
        }
        d.couples.clear();
        d.watchers.clear();
        for (int i = 0; i < groups.size(); i++) {
            Couple c = new Couple(i);
            c.chosen = chosen.get(i);
            for (ServerPlayer p : groups.get(i)) {
                c.members.add(new Member(p.getUUID(), p.getGameProfile().name()));
            }
            d.couples.add(c);
        }
        d.prepared.clear();
        d.phase = MatchData.Phase.DRAW;
        d.paused = false;
        d.elapsed = 0;
        d.endOpen = false;
        d.draw = DRAW_EACH * d.couples.size() + DRAW_END;
        d.starter = by == null ? null : by.getUUID();
        Mishaps.clear(server, d);
        Tether.reset();
        Yank.reset();
        SharedDeath.reset();
        Guide.forget();
        d.changed();
        List<Net.Row> rows = new ArrayList<>();
        StringBuilder log = new StringBuilder();
        for (Couple c : d.couples) {
            List<UUID> ids = new ArrayList<>();
            for (Member m : c.members) {
                ids.add(m.id);
            }
            rows.add(new Net.Row(c.id, c.ship(), ids, c.names(), c.chosen));
            log.append(log.isEmpty() ? "" : ", ").append(c.people()).append(" (").append(c.colour().id).append(")");
        }
        Net.sendAll(server, new Net.Draw(rows, DRAW_EACH));
        Catena.LOG.info("The race starts: {}", log);
        sync(server, d);
        return null;
    }

    /** The draw is over: the shackles close and everybody is chained. */
    private static void begin(MinecraftServer server, MatchData d) {
        d.phase = MatchData.Phase.RUNNING;
        d.nextMishap = Mishaps.every();
        gather(server, d);
        for (Couple c : d.couples) {
            for (Member m : c.members) {
                ServerPlayer p = Chains.player(server, m.id);
                if (p != null) {
                    p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), ModSounds.SHACKLE, SoundSource.PLAYERS, 1.0F, 1.0F);
                }
            }
            server.getPlayerList().broadcastSystemMessage(Component.empty().append(Component.literal("⛓ ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(c.people()).withStyle(c.colour().chat))
                    .append(c.ship().isEmpty() ? Component.empty() : Component.literal(" (" + c.ship() + ")").withStyle(ChatFormatting.GRAY)), false);
        }
        Fx.all(server, Fx.START, 0, 0, "");
        Guide.updateAll(server, true);
        Chains.sync(server);
        syncSoon();
        for (String p : Settings.get().problems) {
            tellStarter(server, d, p);
        }
    }

    /** Every couple together, where its first member is (whoever is alive and here). */
    public static void gather(MinecraftServer server, MatchData d) {
        for (Couple c : d.couples) {
            ServerPlayer lead = null;
            for (Member m : c.members) {
                ServerPlayer p = Chains.player(server, m.id);
                if (!Chains.usable(p) || !p.isAlive()) {
                    continue;
                }
                if (lead == null) {
                    lead = p;
                } else if (p.level() != lead.level() || p.distanceTo(lead) > Chains.length(server)) {
                    Tether.bring(p, lead);
                }
            }
        }
    }

    /** Closes the race: no more chains, who only watched plays again. */
    public static @Nullable String stop(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE && d.prepared.isEmpty()) {
            return "Non c'è nessuna gara.";
        }
        boolean had = d.phase != MatchData.Phase.IDLE;
        Mishaps.stop(server, d, false);
        Mishaps.clear(server, d);
        d.phase = MatchData.Phase.IDLE;
        d.paused = false;
        d.couples.clear();
        d.prepared.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            backToPlay(d, p);
            ModData.set(p, PlayerState.NONE);
        }
        Guide.forget();
        Guide.off(server);
        Tether.reset();
        Yank.reset();
        SharedDeath.reset();
        d.changed();
        Chains.sync(server);
        Fx.all(server, Fx.STOPPED, had ? 1 : 0, 0, "");
        sync(server, d);
        Catena.LOG.info("The race is closed");
        return null;
    }

    /** A spectator who came late (or was let loose) goes back to his game mode. */
    static void backToPlay(MatchData d, ServerPlayer p) {
        GameType mode = d.watchers.remove(p.getUUID());
        if (mode == null) {
            return;
        }
        if (p.isSpectator() && mode != GameType.SPECTATOR) {
            p.setGameMode(mode);
            if (p.isAlive()) {
                TeleportTransition home = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
                p.teleport(home);
                p.resetFallDistance();
            }
        }
        d.changed();
    }

    public static @Nullable String pause(MinecraftServer server, boolean on) {
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return "Non c'è una gara in corso.";
        }
        if (d.paused != on) {
            d.paused = on;
            d.changed();
            if (!on) {
                gather(server, d);
            }
            Chains.sync(server);
            Fx.all(server, Fx.PAUSED, on ? 1 : 0, 0, "");
            Catena.LOG.info("The race is {}", on ? "paused" : "going on");
            syncSoon();
        }
        return null;
    }

    // ------------------------------------------------------------------ how it goes

    /** A couple finished a step of the guide: the others hear about the ones that matter. */
    public static void reached(MinecraftServer server, Couple c, int step) {
        Catena.LOG.info("{} reached step {}", c.people(), step + 1);
        MatchData d = MatchData.get(server);
        if (d.couples.size() < 2 || step < 3) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!c.has(p.getUUID())) {
                Fx.to(p, Fx.RIVALS, c.id, step, c.ship().isEmpty() ? c.people() : c.ship());
            }
        }
    }

    /** The dragon is dead: the couple of who gave it the last blow wins (or the one that hurt it the most). */
    public static void dragonDead(MinecraftServer server, EnderDragon dragon) {
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return;
        }
        Couple winner = null;
        if (dragon.getKillCredit() instanceof ServerPlayer p) {
            winner = d.coupleOf(p.getUUID());
        }
        if (winner == null) {
            double best = 0.0;
            for (Couple c : d.couples) {
                double sum = 0.0;
                for (Member m : c.members) {
                    sum += m.dragon;
                }
                if (sum > best) {
                    best = sum;
                    winner = c;
                }
            }
        }
        if (winner == null) {
            // nobody hurt it (a command): whoever is in the End
            for (Couple c : d.couples) {
                for (Member m : c.members) {
                    ServerPlayer p = Chains.player(server, m.id);
                    if (winner == null && p != null && p.level() == dragon.level()) {
                        winner = c;
                    }
                }
            }
        }
        if (winner == null) {
            Catena.LOG.info("The dragon is dead, but nobody of the race was there");
            return;
        }
        win(server, winner);
    }

    /** {@code winner} wins: its shackles open. */
    public static void win(MinecraftServer server, Couple winner) {
        MatchData d = MatchData.get(server);
        Mishaps.stop(server, d, false);
        winner.winner = true;
        winner.journey = winner.journey.withDone((1 << com.catena.guide.Route.DRAGON.size()) - 1).withDragonDown(true);
        winner.current = com.catena.guide.Route.DRAGON.victory();
        d.phase = MatchData.Phase.FINISHED;
        d.changed();
        Guide.off(server);
        Chains.sync(server);
        sync(server, d);
        Fx.all(server, Fx.VICTORY, winner.id, (int) (d.elapsed / 20), winner.people());
        for (Member m : winner.members) {
            ServerPlayer p = Chains.player(server, m.id);
            if (p != null) {
                Fx.chain(p, Fx.FREE, p.getId(), 0);
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.FALLEN, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
        server.getPlayerList().broadcastSystemMessage(Component.translatable("catena.chat.won", winner.people(), clock(d.elapsed)).withStyle(ChatFormatting.GOLD), false);
        Catena.LOG.info("{} won in {}", winner.people(), clock(d.elapsed));
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }

    // ------------------------------------------------------------------ joining, leaving, the file

    public static void joined(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE) {
            backToPlay(d, p);
        }
        Couple c = d.coupleOf(p.getUUID());
        if (c != null && d.chained() && p.isAlive() && d.chains.isEmpty()) {
            // back in the game: next to the other, not where he left
            for (Member m : c.members) {
                ServerPlayer mate = Chains.player(server, m.id);
                if (mate != null && mate != p && mate.isAlive() && Chains.usable(mate) && (mate.level() != p.level() || mate.distanceTo(p) > Chains.length(server))) {
                    Tether.bring(p, mate);
                    break;
                }
            }
        }
        Mishaps.joined(d, p);
        syncSoon();
    }

    public static void left(ServerPlayer p) {
        Tether.forget(p);
        syncSoon();
    }

    /** The file changed. */
    public static void settingsChanged(MinecraftServer server, double lengthBefore) {
        MatchData d = MatchData.get(server);
        if (Settings.get().length != lengthBefore) {
            d.length = 0.0;
            d.changed();
        }
        for (String p : Settings.get().problems) {
            tellStarter(server, d, p);
        }
        if (Settings.get().problems.isEmpty()) {
            tellStarter(server, d, null);
        }
        Guide.updateAll(server, true);
        syncSoon();
    }

    /** Something wrong in the file (null = read again and fine): to who started the race, or to the operators. */
    private static void tellStarter(MinecraftServer server, MatchData d, @Nullable String problem) {
        Component text = problem == null ? Component.translatable("catena.chat.file_ok").withStyle(ChatFormatting.GREEN)
                : Component.literal("catena.json: " + problem).withStyle(ChatFormatting.RED);
        ServerPlayer starter = d.starter == null ? null : Chains.player(server, d.starter);
        if (starter != null) {
            starter.sendSystemMessage(text);
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (server.getPlayerList().isOp(p.nameAndId())) {
                p.sendSystemMessage(text);
            }
        }
    }

    // ------------------------------------------------------------------ the clients

    public static Net.GameState state(MinecraftServer server, MatchData d) {
        List<Net.Team> teams = new ArrayList<>();
        for (Couple c : d.couples) {
            List<Net.Person> people = new ArrayList<>();
            for (Member m : c.members) {
                people.add(new Net.Person(m.id, m.name, server.getPlayerList().getPlayer(m.id) != null, m.faults, m.yanks, (float) m.dragged, (float) m.dragging,
                        (float) m.dragon));
            }
            teams.add(new Net.Team(c.id, c.ship(), people, c.deaths, c.current, c.progress, c.max, c.winner));
        }
        return new Net.GameState(d.phase.ordinal(), d.paused, (int) d.elapsed, d.mishap, d.spin, d.mishapLeft, d.mishapTotal,
                Settings.get().mishaps && d.mishap < 0 ? d.nextMishap : -1, teams);
    }

    public static void sync(MinecraftServer server, MatchData d) {
        Net.sendAll(server, state(server, d));
    }
}
