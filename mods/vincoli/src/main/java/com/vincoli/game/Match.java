package com.vincoli.game;

import com.vincoli.Vincoli;
import com.vincoli.config.Settings;
import com.vincoli.data.ModData;
import com.vincoli.guide.Guide;
import com.vincoli.net.Fx;
import com.vincoli.net.Net;
import com.vincoli.rule.Bodies;
import com.vincoli.rule.Ties;
import com.vincoli.vincolo.Action;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.portal.TeleportTransition;
import org.jspecify.annotations.Nullable;

/**
 * The match: jobs (everybody can do one thing only) or constraints drawn at random; from "avvia" on everything goes by
 * itself, changes included, until somebody writes /vincoli ferma.
 */
public final class Match {
    private Match() {
    }

    // ---- the scene of the cards, the same on every client ({@link com.vincoli.client.hud.CardsHud})
    /** Ticks before the first card is turned, and between one and the next. */
    public static final int FIRST_CARD = 44;
    public static final int EACH_CARD = 13;
    /** After the last card, before the constraints are really on. */
    public static final int LAST_CARD = 10;
    /** In a change everything passes from hand to hand at this tick: the hats take off at 20 and land here. */
    public static final int HATS_FLY = 20;
    public static final int CHANGE_AT = 36;

    private static final Random RANDOM = new Random();
    private static boolean syncNow;
    private static int syncTimer;
    private static int second;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Match::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Bodies.reset();
            Ties.reset();
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof EnderDragon dragon && source.getEntity() instanceof ServerPlayer p && taken > 0.0F) {
                Member m = MatchData.get(dragon.level().getServer()).member(p.getUUID());
                if (m != null) {
                    m.dragon += taken;
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer p) {
                MatchData d = MatchData.get(p.level().getServer());
                Member m = d.member(p.getUUID());
                if (m != null && d.phase == MatchData.Phase.RUNNING) {
                    m.deaths++;
                    d.changed();
                    syncSoon();
                }
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old, fresh, alive) -> syncSoon());
    }

    public static void syncSoon() {
        syncNow = true;
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        try {
            if (d.phase == MatchData.Phase.DEAL) {
                if (--d.deal <= 0) {
                    begin(server, d);
                }
                d.changed();
            } else if (d.playing() && !d.paused) {
                if (!d.changing.isEmpty() && --d.deal <= 0) {
                    changeNow(server, d);
                }
                if (d.phase == MatchData.Phase.RUNNING && anybody(server, d)) {
                    d.elapsed++;
                    if (changeEvery(d) > 0 && d.changing.isEmpty() && --d.next <= 0) {
                        change(server, d);
                    }
                }
                d.changed();
            }
            if (++second >= 20) {
                second = 0;
                everySecond(server, d);
            }
            Bodies.tick(server);
            Ties.tick(server, d);
        } catch (RuntimeException e) {
            Vincoli.LOG.error("The match stumbled", e);
        }
        if (syncNow || ++syncTimer >= 40) {
            syncNow = false;
            syncTimer = 0;
            sync(server, d);
        }
    }

    private static boolean anybody(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (d.member(p.getUUID()) != null) {
                return true;
            }
        }
        return false;
    }

    private static void everySecond(MinecraftServer server, MatchData d) {
        boolean playing = d.playing();
        for (Member m : d.members) {
            m.away = server.getPlayerList().getPlayer(m.id) == null ? Math.min(m.away + 20, 20 * 86400) : 0;
        }
        if (playing) {
            covers(server, d);
        }
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            Member m = d.member(p.getUUID());
            if (m != null) {
                m.name = p.getGameProfile().name();
            } else if (playing && canPlay(p) && p.isAlive() && !d.watchers.containsKey(p.getUUID())) {
                late(server, d, p);
            }
        }
        apply(server, d);
        Ties.pair(server, d);
    }

    /** Whatever happened (a death, another dimension, another world): everybody has what the match says, and nothing else. */
    private static void apply(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int should = d.mask(p.getUUID());
            if (ModData.mask(p) != should) {
                Bodies.become(p, should);
                syncSoon();
            }
        }
    }

    public static boolean canPlay(ServerPlayer p) {
        return p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
    }

    // ------------------------------------------------------------------ the jobs

    /** The jobs for {@code n} players, the four that matter first. */
    private static List<Vincolo> jobs(int n) {
        Settings s = Settings.get();
        List<Vincolo> out = new ArrayList<>();
        for (Action a : Action.values()) {
            int from = a == Action.USARE ? s.useFrom : a == Action.APRIRE ? s.openFrom : 1;
            if (from > 0 && n >= from) {
                out.add(a.job());
            }
        }
        return out;
    }

    /** What each of {@code n} players gets: one job each; when they are few somebody has two; when they are many some are repeated. */
    private static List<Integer> dealJobs(int n) {
        List<Vincolo> jobs = jobs(n);
        Collections.shuffle(jobs, RANDOM);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(jobs.get(i % jobs.size()).bit());
        }
        if (n > 1) {
            for (int i = n; i < jobs.size(); i++) {
                out.set(i % n, out.get(i % n) | jobs.get(i).bit());
            }
        }
        Collections.shuffle(out, RANDOM);
        return out;
    }

    /** The job for one more player: one nobody has, or the one the fewest have. */
    private static int spareJob(MatchData d) {
        Vincolo best = Vincolo.ROMPERE;
        int least = Integer.MAX_VALUE;
        for (Vincolo v : jobs(d.members.size() + 1)) {
            int n = 0;
            for (Member m : d.members) {
                n += v.in(m.mask) ? 1 : 0;
            }
            if (n < least) {
                least = n;
                best = v;
            }
        }
        return best.bit();
    }

    private static boolean taken(MatchData d, int job) {
        return d.members.stream().anyMatch(m -> (m.mask & job) != 0);
    }

    /** Who has the most jobs, if he has more than one. */
    private static @Nullable Member richest(MatchData d) {
        Member best = null;
        int most = 1;
        for (Member m : d.members) {
            int n = Integer.bitCount(m.mask & Vincolo.JOBS);
            if (n > most) {
                most = n;
                best = m;
            }
        }
        return best;
    }

    /** Everybody the job of who is a few places ahead: the turn where the fewest keep theirs. */
    private static Map<UUID, Member> pass(MatchData d) {
        List<Member> all = new ArrayList<>(d.members);
        Collections.shuffle(all, RANDOM);
        int best = 1;
        int kept = Integer.MAX_VALUE;
        for (int shift = 1; shift < all.size(); shift++) {
            int same = 0;
            for (int i = 0; i < all.size(); i++) {
                same += Integer.bitCount(all.get(i).mask & all.get((i + shift) % all.size()).mask);
            }
            if (same < kept) {
                kept = same;
                best = shift;
            }
        }
        Map<UUID, Member> from = new HashMap<>();
        for (int i = 0; i < all.size(); i++) {
            from.put(all.get(i).id, all.get((i + best) % all.size()));
        }
        return from;
    }

    // ------------------------------------------------------------------ at random

    /** Constraints drawn for everybody: no two the same while there are enough, never the ones each had just now. */
    private static Map<UUID, Integer> draw(MatchData d, int change) {
        Settings s = Settings.get();
        List<Vincolo> own = new ArrayList<>();
        List<Vincolo> group = new ArrayList<>();
        for (Vincolo v : Vincolo.list(s.drawn)) {
            (v.shared() ? group : own).add(v);
        }
        Map<UUID, Integer> out = new HashMap<>();
        boolean all = !group.isEmpty() && d.members.size() > 1 && (own.isEmpty() || s.groupEvery > 0 && change > 0 && change % s.groupEvery == 0);
        if (all) {
            Vincolo v = group.get((s.groupEvery > 0 ? change / s.groupEvery : change) % group.size());
            for (Member m : d.members) {
                out.put(m.id, v.bit());
            }
            return out;
        }
        if (own.isEmpty()) {
            own.add(Vincolo.NIENTE_SALTO);
        }
        int each = Math.min(s.howMany, own.size());
        List<Vincolo> deck = new ArrayList<>();
        for (int round = 0; round < each; round++) {
            for (Member m : d.members) {
                int mine = out.getOrDefault(m.id, 0);
                out.put(m.id, mine | pick(deck, own, mine, m.mask).bit());
            }
        }
        return out;
    }

    /** One more from the deck (shuffled again when it is over): not one he has, not what cannot go with it, not one of before if there is a choice. */
    private static Vincolo pick(List<Vincolo> deck, List<Vincolo> own, int mine, int before) {
        for (int strict = 2; strict >= 0; strict--) {
            for (int refill = 0; refill < 2; refill++) {
                for (int i = 0; i < deck.size(); i++) {
                    Vincolo v = deck.get(i);
                    boolean fits = !v.in(mine) && (v.against() & mine) == 0;
                    if (fits && (strict < 2 || !v.in(before)) || strict == 0) {
                        deck.remove(i);
                        return v;
                    }
                }
                if (strict == 2 && !deck.isEmpty() || refill == 1) {
                    break;
                }
                List<Vincolo> again = new ArrayList<>(own);
                Collections.shuffle(again, RANDOM);
                deck.addAll(again);
            }
        }
        return own.get(RANDOM.nextInt(own.size()));
    }

    // ------------------------------------------------------------------ who comes, who goes

    /** Somebody in the middle of the match without anything. */
    private static void late(MinecraftServer server, MatchData d, ServerPlayer p) {
        String name = p.getGameProfile().name();
        if (Settings.get().latePlay) {
            Member m = new Member(p.getUUID(), name);
            int mask = 0;
            if (d.jobsMode) {
                mask = spareJob(d);
                Member rich = richest(d);
                if (rich != null && taken(d, mask)) {
                    // everybody has something to do already: one of the two jobs of who has two
                    List<Vincolo> his = Vincolo.list(rich.mask & Vincolo.JOBS);
                    mask = his.get(RANDOM.nextInt(his.size())).bit();
                    rich.mask &= ~mask;
                    Fx.all(server, Fx.COVER, mask, 2, name + "|" + rich.name);
                }
            }
            d.members.add(m);
            if (!d.jobsMode) {
                mask = draw(d, 1).getOrDefault(m.id, Vincolo.NIENTE_SALTO.bit());
                for (Member o : d.members) {
                    if (o != m && (o.mask & (Vincolo.VITA_CONDIVISA.bit() | Vincolo.LEGATI.bit())) != 0) {
                        mask = o.mask;
                    }
                }
            }
            m.mask = mask;
            if (!d.changing.isEmpty()) {
                d.changing.put(m.id, mask);
            }
            Bodies.become(p, d.mask(m.id));
            Fx.to(p, Fx.YOURS, mask, 0, "");
            Vincoli.LOG.info("{} arrived late: {}", name, Vincolo.ids(mask));
        } else {
            d.watchers.put(p.getUUID(), p.gameMode());
            p.setGameMode(GameType.SPECTATOR);
            Fx.to(p, Fx.YOURS, -1, 0, "");
            Vincoli.LOG.info("{} arrived late: he watches", name);
        }
        d.changed();
        syncSoon();
    }

    /** Who has been away for a while leaves his job to somebody else, until he comes back. */
    private static void covers(MinecraftServer server, MatchData d) {
        int limit = Settings.get().coverSeconds * 20;
        for (Member m : d.members) {
            ServerPlayer stand = m.cover == null ? null : server.getPlayerList().getPlayer(m.cover);
            boolean needed = limit > 0 && m.away >= limit && (m.mask & Vincolo.JOBS) != 0 && !elsewhere(server, d, m);
            if (m.cover != null && (!needed || stand == null)) {
                Member was = d.member(m.cover);
                m.cover = null;
                d.changed();
                if (m.away == 0 && was != null) {
                    Fx.all(server, Fx.COVER, m.mask, 1, m.name + "|" + was.name);
                    Vincoli.LOG.info("{} is back: {} is his again", m.name, Vincolo.ids(m.mask));
                }
                stand = null;
            }
            if (needed && m.cover == null) {
                Member best = null;
                int least = Integer.MAX_VALUE;
                for (Member o : d.members) {
                    int has = Integer.bitCount(d.mask(o.id) & Vincolo.JOBS);
                    if (o.away == 0 && has < least) {
                        least = has;
                        best = o;
                    }
                }
                if (best != null) {
                    m.cover = best.id;
                    d.changed();
                    Fx.all(server, Fx.COVER, m.mask, 0, m.name + "|" + best.name);
                    Vincoli.LOG.info("{} is away: {} is done by {}", m.name, Vincolo.ids(m.mask), best.name);
                }
            }
        }
    }

    /** Somebody who is here has all of his jobs anyway. */
    private static boolean elsewhere(MinecraftServer server, MatchData d, Member m) {
        int here = 0;
        for (Member o : d.members) {
            if (o != m && o.away == 0) {
                here |= o.mask;
            }
        }
        return (m.mask & Vincolo.JOBS & ~here) == 0;
    }

    public static void joined(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE) {
            backToPlay(d, p);
        }
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.away = 0;
        }
        int should = d.mask(p.getUUID());
        if (ModData.mask(p) != should) {
            ModData.setMask(p, should);
        }
        syncSoon();
    }

    public static void left(ServerPlayer p) {
        Bodies.forget(p);
        Ties.forget(p);
        syncSoon();
    }

    // ------------------------------------------------------------------ start and stop

    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by, boolean jobs, double minutes) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.RUNNING || d.phase == MatchData.Phase.DEAL) {
            return "La partita è già in corso: chiudila prima con /vincoli ferma.";
        }
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (canPlay(p) || d.watchers.containsKey(p.getUUID())) {
                players.add(p);
            }
        }
        if (players.isEmpty()) {
            return "Non c'è nessuno in sopravvivenza (chi è in creativa o spettatore non conta).";
        }
        stop(server, true);
        Collections.shuffle(players, RANDOM);
        for (ServerPlayer p : players) {
            d.members.add(new Member(p.getUUID(), p.getGameProfile().name()));
        }
        d.jobsMode = jobs;
        if (jobs) {
            List<Integer> deck = dealJobs(d.members.size());
            for (int i = 0; i < d.members.size(); i++) {
                d.members.get(i).mask = deck.get(i);
            }
        } else {
            Map<UUID, Integer> drawn = draw(d, 0);
            for (Member m : d.members) {
                m.mask = drawn.getOrDefault(m.id, 0);
            }
        }
        d.phase = MatchData.Phase.DEAL;
        d.paused = false;
        d.elapsed = 0;
        d.changes = 0;
        d.minutes = minutes;
        d.next = changeEvery(d);
        d.deal = FIRST_CARD + EACH_CARD * d.members.size() + LAST_CARD;
        d.starter = by == null ? null : by.getUUID();
        d.changed();
        Guide.reset(server);
        List<Net.Card> cards = new ArrayList<>();
        for (Member m : d.members) {
            cards.add(new Net.Card(m.id, m.name, m.mask, ""));
        }
        Net.sendAll(server, new Net.Cards(cards, false));
        Vincoli.LOG.info("The match starts ({}): {}", jobs ? "jobs" : "at random", told(d));
        sync(server, d);
        return null;
    }

    private static String told(MatchData d) {
        List<String> all = new ArrayList<>();
        for (Member m : d.members) {
            all.add(m.name + " = " + Vincolo.ids(m.mask));
        }
        return String.join("; ", all);
    }

    /** The cards are on the table: from now on it counts. */
    private static void begin(MinecraftServer server, MatchData d) {
        d.phase = MatchData.Phase.RUNNING;
        d.deal = 0;
        d.changed();
        apply(server, d);
        inChat(server, d);
        Fx.all(server, Fx.START, 0, 0, "");
        Guide.update(server, true);
        syncSoon();
        for (String p : Settings.get().problems) {
            tellStarter(server, d, p);
        }
    }

    private static void inChat(MinecraftServer server, MatchData d) {
        for (Member m : d.members) {
            var line = Component.empty().append(Vincolo.glyphs(m.mask)).append(" ").append(Component.literal(m.name).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
            boolean first = true;
            for (Vincolo v : Vincolo.list(m.mask)) {
                line.append(first ? Component.empty() : Component.literal(" + ").withStyle(ChatFormatting.GRAY)).append(v.title());
                first = false;
            }
            server.getPlayerList().broadcastSystemMessage(line, false);
        }
    }

    /** /vincoli ferma: everything goes, also what was given by hand. */
    public static @Nullable String stop(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE && d.hand.isEmpty()) {
            return "Non c'è niente da fermare.";
        }
        stop(server, false);
        Fx.all(server, Fx.STOPPED, 0, 0, "");
        Vincoli.LOG.info("Everything is closed: nobody has constraints any more");
        return null;
    }

    private static void stop(MinecraftServer server, boolean another) {
        MatchData d = MatchData.get(server);
        d.phase = MatchData.Phase.IDLE;
        d.paused = false;
        d.members.clear();
        d.changing.clear();
        d.ties.clear();
        d.minutes = -1.0;
        d.deal = 0;
        if (!another) {
            d.hand.clear();
        }
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            backToPlay(d, p);
        }
        apply(server, d);
        d.changed();
        sync(server, d);
        Guide.update(server, true);
    }

    /** A spectator who came late goes back to his game mode. */
    private static void backToPlay(MatchData d, ServerPlayer p) {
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
        if (!d.playing() && d.hand.isEmpty()) {
            return "Non c'è una partita in corso.";
        }
        if (d.paused != on) {
            d.paused = on;
            d.changed();
            Fx.all(server, Fx.PAUSED, on ? 1 : 0, 0, "");
            Vincoli.LOG.info("The match is {}", on ? "paused" : "going on");
            sync(server, d);
        }
        return null;
    }

    // ------------------------------------------------------------------ by hand

    /** /vincoli dai: at once, on top of the rest, with or without a match. */
    public static @Nullable String give(MinecraftServer server, ServerPlayer p, Vincolo v) {
        MatchData d = MatchData.get(server);
        int has = d.mask(p.getUUID());
        if (v.in(has)) {
            return p.getGameProfile().name() + " ce l'ha già.";
        }
        for (Vincolo o : Vincolo.list(has & v.against())) {
            take(server, p, o.bit());
        }
        d.hand.merge(p.getUUID(), v.bit(), (a, b) -> a | b);
        d.changed();
        apply(server, d);
        Ties.pair(server, d);
        Fx.to(p, Fx.YOURS, v.bit(), 1, "");
        Vincoli.LOG.info("By hand: {} has {}", p.getGameProfile().name(), v.id);
        sync(server, d);
        return null;
    }

    /** /vincoli togli: {@code bits} go away, wherever they came from. */
    public static @Nullable String take(MinecraftServer server, ServerPlayer p, int bits) {
        MatchData d = MatchData.get(server);
        if ((d.mask(p.getUUID()) & bits) == 0) {
            return p.getGameProfile().name() + " non ce l'ha.";
        }
        int left = d.hand.getOrDefault(p.getUUID(), 0) & ~bits;
        if (left == 0) {
            d.hand.remove(p.getUUID());
        } else {
            d.hand.put(p.getUUID(), left);
        }
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.mask &= ~bits;
        }
        for (Member o : d.members) {
            if (p.getUUID().equals(o.cover)) {
                o.cover = null;
            }
        }
        d.changed();
        apply(server, d);
        Ties.pair(server, d);
        Fx.to(p, Fx.YOURS, 0, 1, "");
        Vincoli.LOG.info("By hand: {} has {}", p.getGameProfile().name(), Vincolo.ids(d.mask(p.getUUID())));
        sync(server, d);
        return null;
    }

    // ------------------------------------------------------------------ the change

    /** Ticks between one change and the next (0 = never). */
    public static int changeEvery(MatchData d) {
        double minutes = d.minutes >= 0.0 ? d.minutes : Settings.get().changeMinutes;
        return minutes <= 0.0 ? 0 : Math.max(400, (int) Math.round(minutes * 1200.0));
    }

    /** Everybody gets something else, now. */
    public static @Nullable String change(MinecraftServer server, MatchData d) {
        d.next = changeEvery(d);
        if (d.phase != MatchData.Phase.RUNNING || !d.changing.isEmpty()) {
            return "Per cambiare serve una partita in corso (/vincoli avvia ruoli).";
        }
        if (d.jobsMode && d.members.size() < 2) {
            return "Da solo non hai nessuno con cui scambiare.";
        }
        d.changes++;
        List<Net.Card> cards = new ArrayList<>();
        d.changing.clear();
        if (d.jobsMode) {
            Map<UUID, Member> from = pass(d);
            for (Member m : d.members) {
                Member was = from.get(m.id);
                d.changing.put(m.id, was.mask);
                cards.add(new Net.Card(m.id, m.name, was.mask, was.name));
            }
        } else {
            Map<UUID, Integer> drawn = draw(d, d.changes);
            for (Member m : d.members) {
                int mask = drawn.getOrDefault(m.id, 0);
                d.changing.put(m.id, mask);
                cards.add(new Net.Card(m.id, m.name, mask, ""));
            }
        }
        d.deal = CHANGE_AT;
        d.changed();
        Net.sendAll(server, new Net.Cards(cards, true));
        return null;
    }

    private static void changeNow(MinecraftServer server, MatchData d) {
        for (Map.Entry<UUID, Integer> e : d.changing.entrySet()) {
            Member m = d.member(e.getKey());
            if (m != null) {
                m.mask = e.getValue();
                m.cover = null;
            }
        }
        d.changing.clear();
        d.deal = 0;
        d.changed();
        apply(server, d);
        Ties.pair(server, d);
        inChat(server, d);
        Vincoli.LOG.info("Change {}: {}", d.changes, told(d));
        Fx.all(server, Fx.CHANGED, d.changes, 0, "");
        sync(server, d);
    }

    // ------------------------------------------------------------------ the end

    /** The dragon is dead. */
    public static void dragonDead(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase != MatchData.Phase.RUNNING) {
            return;
        }
        d.phase = MatchData.Phase.FINISHED;
        d.changing.clear();
        d.changed();
        sync(server, d);
        Fx.all(server, Fx.VICTORY, (int) (d.elapsed / 20), 0, "");
        Vincoli.LOG.info("The dragon is dead after {}", clock(d.elapsed));
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }

    // ------------------------------------------------------------------ the file

    /** The file changed. */
    public static void settingsChanged(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        for (String p : Settings.get().problems) {
            tellStarter(server, d, p);
        }
        if (Settings.get().problems.isEmpty()) {
            tellStarter(server, d, null);
        }
        if (d.playing() && d.minutes < 0.0 && d.next <= 0) {
            d.next = changeEvery(d);
        }
        Guide.update(server, true);
        syncSoon();
    }

    /** Something wrong in the file (null = read again and fine): to who started the match, or to the operators. */
    private static void tellStarter(MinecraftServer server, MatchData d, @Nullable String problem) {
        Component text = problem == null ? Component.literal("vincoli.json: riletto, tutto a posto.").withStyle(ChatFormatting.GREEN)
                : Component.literal("vincoli.json: " + problem).withStyle(ChatFormatting.RED);
        ServerPlayer starter = d.starter == null ? null : server.getPlayerList().getPlayer(d.starter);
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
        List<Net.Person> people = new ArrayList<>();
        // while the cards are dealt nobody must know: it comes with them
        boolean secret = d.phase == MatchData.Phase.DEAL;
        for (Member m : d.members) {
            String covers = "";
            for (Member o : d.members) {
                if (m.id.equals(o.cover)) {
                    covers = o.name;
                }
            }
            boolean here = server.getPlayerList().getPlayer(m.id) != null;
            int mask = secret ? 0 : here ? d.mask(m.id) : m.cover != null ? 0 : m.mask;
            people.add(new Net.Person(m.id, m.name, mask, here, covers, work(m), m.denied, m.dragon, m.deaths));
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (d.member(p.getUUID()) == null && d.mask(p.getUUID()) != 0) {
                people.add(new Net.Person(p.getUUID(), p.getGameProfile().name(), d.mask(p.getUUID()), true, "", List.of(), 0, 0.0F, 0));
            }
        }
        Settings s = Settings.get();
        return new Net.GameState(d.phase.ordinal(), d.paused, (int) d.elapsed, d.jobs(), d.phase == MatchData.Phase.RUNNING && changeEvery(d) > 0 ? d.next : -1,
                s.f("corda_blocchi"), s.n("mouse_alla_rovescia") >= 0.5, List.copyOf(d.ties), people);
    }

    private static List<Integer> work(Member m) {
        List<Integer> out = new ArrayList<>();
        for (int w : m.work) {
            out.add(w);
        }
        return out;
    }

    public static void sync(MinecraftServer server, MatchData d) {
        Net.sendAll(server, state(server, d));
    }

    /** For the command: who has what, in words. */
    public static String has(MatchData d, UUID id) {
        return Vincolo.ids(d.mask(Objects.requireNonNull(id)));
    }
}
