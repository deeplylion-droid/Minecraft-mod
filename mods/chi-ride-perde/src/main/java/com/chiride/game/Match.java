package com.chiride.game;

import com.chiride.ChiRide;
import com.chiride.ModSounds;
import com.chiride.config.Settings;
import com.chiride.guide.Guide;
import com.chiride.net.Fx;
import com.chiride.net.Net;
import com.chiride.voice.Severity;
import com.chiride.voice.Voices;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

/** The match: from "avvia" on whoever laughs loses a heart for good, until one serious person is left or the dragon is dead. */
public final class Match {
    private Match() {
    }

    /** Ticks of the opening: three knocks, "silence in the hall". */
    public static final int OPENING = 80;
    /** The jokes on who laughs (chiride.ha_riso.0, .1...). */
    public static final int JOKES = 16;
    private static final Identifier HEALTH = ChiRide.id("cuori");

    private static boolean syncNow;
    private static int syncTimer;
    private static int second;
    /** Who left the server with hearts still, and when (ticks of the match); after {@link #GONE} ticks he is not waited for. */
    private static final Map<UUID, Long> AWAY = new HashMap<>();
    private static final int GONE = 12000;
    private static byte[] lastMeters = new byte[0];
    private static int lastJoke = -1;
    /** What each player's voice chat is set to ({@link Net#MIC_OK}...). */
    private static final Map<UUID, Integer> MICS = new HashMap<>();
    /** The best laugh of the match, to be heard again at the end (only in memory). */
    private static @Nullable Best best;
    private static int bestIn;

    private record Best(UUID who, String name, short[] clip, int percent, long at) {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Match::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MICS.clear();
            best = null;
            bestIn = 0;
            lastMeters = new byte[0];
            Var.reset();
            Trial.reset();
            Ghosts.reset();
            AWAY.clear();
        });
    }

    public static void syncSoon() {
        syncNow = true;
    }

    // ------------------------------------------------------------------ the tick

    private static void tick(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        try {
            listen(server, d);
            if (d.phase == MatchData.Phase.OPENING) {
                if (--d.wait <= 0) {
                    begin(server, d);
                }
                d.changed();
            } else if (d.running()) {
                d.elapsed++;
                for (Voices.Laugh l = Voices.laugh(); l != null; l = Voices.laugh()) {
                    ServerPlayer p = server.getPlayerList().getPlayer(l.who());
                    Member m = d.member(l.who());
                    if (p != null && m != null) {
                        laughed(server, d, p, m, l.percent(), l.why());
                    }
                }
                Var.tick(server, d);
                Temptations.tick(server, d);
                d.changed();
            } else if (Trial.on()) {
                Trial.tick(server);
            }
            if (bestIn > 0 && --bestIn == 0) {
                playBest(server);
            }
            meters(server, d);
            if (++second >= 20) {
                second = 0;
                everySecond(server, d);
            }
        } catch (RuntimeException e) {
            ChiRide.LOG.error("The match stumbled", e);
        }
        if (syncNow || ++syncTimer >= 40) {
            syncNow = false;
            syncTimer = 0;
            sync(server, d);
        }
    }

    /** Who is listened to: whoever still has hearts (everybody during the rehearsal). */
    private static void listen(MinecraftServer server, MatchData d) {
        Set<UUID> who = new HashSet<>();
        if (d.running() || Trial.on()) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Member m = d.member(p.getUUID());
                if (Trial.on() ? !p.isSpectator() : m != null && !m.out && canPlay(p)) {
                    who.add(p.getUUID());
                }
            }
        }
        Voices.listenTo(who, id -> severity(d, id));
    }

    public static Severity severity(MatchData d, UUID id) {
        return d.severities.getOrDefault(id, Settings.get().severity);
    }

    /** The meters of everybody, ten times a second. */
    private static void meters(MinecraftServer server, MatchData d) {
        if (server.getTickCount() % 2 != 0) {
            return;
        }
        if (!(d.running() || Trial.on())) {
            // in pause nobody has to hold anything back
            if (lastMeters.length > 0) {
                Net.sendAll(server, new Net.Meters(new byte[lastMeters.length]));
                lastMeters = new byte[0];
            }
            return;
        }
        List<UUID> people = people(server, d).stream().map(Net.Person::id).toList();
        byte[] now = new byte[Math.min(64, people.size())];
        for (int i = 0; i < now.length; i++) {
            UUID id = people.get(i);
            now[i] = (byte) (Math.round(Voices.meter(id) * 100.0F) | (Voices.talks(id) ? 128 : 0));
        }
        if (!Arrays.equals(now, lastMeters)) {
            lastMeters = now;
            Net.sendAll(server, new Net.Meters(now));
        }
    }

    private static void everySecond(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Member m = d.member(p.getUUID());
            if (m != null && !m.name.equals(p.getGameProfile().name())) {
                m.name = p.getGameProfile().name();
                d.changed();
            }
            if (m == null && d.phase == MatchData.Phase.RUNNING && canPlay(p) && Settings.get().latePlays) {
                d.members.add(new Member(p.getUUID(), p.getGameProfile().name(), d.hearts, d.elapsed));
                d.changed();
                syncSoon();
                ChiRide.LOG.info("{} joins the match", p.getGameProfile().name());
            }
            health(d, p);
        }
        Ghosts.check(server, d);
        if (d.running()) {
            for (Member m : List.copyOf(d.members)) {
                // his last heart was being judged when the server was closed
                if (d.phase == MatchData.Phase.RUNNING && !m.out && m.hearts <= 0 && !Var.about(m.id)) {
                    eliminate(server, d, m);
                }
            }
            alone(server, d);
        }
    }

    /** Everybody else is out, or has gone home and does not come back: the last one has won. */
    private static void alone(MinecraftServer server, MatchData d) {
        Member here = null;
        int all = 0;
        boolean waiting = false;
        for (Member m : d.alive()) {
            all++;
            if (server.getPlayerList().getPlayer(m.id) != null) {
                AWAY.remove(m.id);
                waiting |= here != null;
                here = m;
            } else {
                waiting |= d.elapsed - AWAY.computeIfAbsent(m.id, x -> d.elapsed) < GONE;
            }
        }
        if (d.phase == MatchData.Phase.RUNNING && here != null && all > 1 && !waiting && !Var.busy()) {
            ChiRide.LOG.info("The others have been away for ten minutes: {} is the last one", here.name);
            over(server, d, here, false);
        }
    }

    public static boolean canPlay(ServerPlayer p) {
        return p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE;
    }

    /** As many hearts as he has left (two half hearts each; at least one heart while the VAR decides about the last). */
    private static void health(MatchData d, ServerPlayer p) {
        AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
        if (a == null) {
            return;
        }
        Member m = d.member(p.getUUID());
        boolean counts = m != null && !m.out && (d.phase == MatchData.Phase.RUNNING || d.phase == MatchData.Phase.OPENING);
        if (!counts) {
            if (a.hasModifier(HEALTH)) {
                a.removeModifier(HEALTH);
            }
            return;
        }
        double add = Math.max(1, m.hearts) * 2.0 - a.getBaseValue();
        AttributeModifier now = a.getModifier(HEALTH);
        if (now == null || now.amount() != add) {
            double before = a.getValue();
            a.addOrUpdateTransientModifier(new AttributeModifier(HEALTH, add, AttributeModifier.Operation.ADD_VALUE));
            if (a.getValue() > before) {
                p.setHealth((float) Math.min(a.getValue(), p.getHealth() + a.getValue() - before));
            } else if (p.getHealth() > a.getValue()) {
                p.setHealth((float) a.getValue());
            }
        }
    }

    // ------------------------------------------------------------------ laughing

    private static int joke() {
        int n = (int) (Math.random() * (JOKES - 1));
        lastJoke = n >= lastJoke && lastJoke >= 0 ? n + 1 : n;
        return lastJoke;
    }

    /** He laughed: a heart less, one more piece of the clown, and the VAR. */
    static void laughed(MinecraftServer server, MatchData d, ServerPlayer p, Member m, int percent, String why) {
        if (m.out || m.hearts <= 0 || !canPlay(p)) {
            return;
        }
        m.laughs++;
        m.laughed(d.elapsed);
        take(d, p, m);
        ChiRide.LOG.info("{} laughed ({} %, {}): {} hearts left", m.name, percent, why, m.hearts);
        Fx.all(server, Fx.LAUGH, m.id, m.hearts, joke(), m.name);
        sound(p, ModSounds.LAUGHED, 48.0F, 1.0F);
        Var.heard(server, d, m, percent);
        sync(server, d);
    }

    /** One heart less (whether he is out is decided by the caller). */
    static void take(MatchData d, @Nullable ServerPlayer p, Member m) {
        m.hearts = Math.max(0, m.hearts - 1);
        d.changed();
        if (p != null) {
            health(d, p);
            p.level().broadcastDamageEvent(p, p.damageSources().generic());
        }
        syncSoon();
    }

    static void giveBack(MatchData d, @Nullable ServerPlayer p, Member m) {
        m.hearts = Math.min(20, m.hearts + 1);
        d.changed();
        if (p != null) {
            health(d, p);
        }
        syncSoon();
    }

    /** No hearts left: a ghost clown. */
    static void eliminate(MinecraftServer server, MatchData d, Member m) {
        if (m.out) {
            return;
        }
        m.serious(d.elapsed);
        m.hearts = 0;
        m.out = true;
        m.outAt = d.elapsed;
        d.changed();
        ServerPlayer p = server.getPlayerList().getPlayer(m.id);
        if (p != null) {
            health(d, p);
            Ghosts.make(p, m);
        }
        int left = d.alive().size();
        ChiRide.LOG.info("{} is out, {} left", m.name, left);
        Fx.all(server, Fx.OUT, m.id, left, 0, m.name);
        sync(server, d);
        if (d.members.size() >= 2 && left <= 1) {
            over(server, d, left == 1 ? d.alive().getFirst() : m, false);
        } else if (left == 0) {
            over(server, d, null, false);
        }
    }

    // ------------------------------------------------------------------ start and stop

    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.RUNNING || d.phase == MatchData.Phase.OPENING) {
            return "La partita è già cominciata (per ricominciare: /risate ferma e poi /risate avvia).";
        }
        List<ServerPlayer> who = server.getPlayerList().getPlayers().stream().filter(Match::canPlay).toList();
        if (who.isEmpty()) {
            return "Non c'è nessuno in sopravvivenza: chi gioca deve essere in sopravvivenza (o avventura).";
        }
        if (d.phase == MatchData.Phase.FINISHED) {
            clean(server, d);
        }
        Trial.stop(server, false);
        Settings s = Settings.get();
        d.phase = MatchData.Phase.OPENING;
        d.wait = OPENING;
        d.paused = false;
        d.starter = by == null ? null : by.getUUID();
        d.hearts = s.hearts;
        d.elapsed = 0;
        d.tempt = -1;
        d.temptLeft = 0;
        d.next = Temptations.first();
        d.winner = null;
        d.dragon = false;
        d.members.clear();
        for (ServerPlayer p : who) {
            d.members.add(new Member(p.getUUID(), p.getGameProfile().name(), d.hearts, 0L));
        }
        best = null;
        bestIn = 0;
        Var.reset();
        Ghosts.reset();
        AWAY.clear();
        d.changed();
        for (ServerPlayer p : who) {
            health(d, p);
            p.setHealth(p.getMaxHealth());
        }
        Guide.reset(server);
        sync(server, d);
        Fx.all(server, Fx.OPENING, Fx.NOBODY, d.hearts, 0, "");
        ChiRide.LOG.info("The match starts: {} with {} hearts each, severity {}, voice chat {}", String.join(", ", d.members.stream().map(m -> m.name).toList()), d.hearts, s.severity.id, Voices.hears());
        return null;
    }

    private static void begin(MinecraftServer server, MatchData d) {
        d.phase = MatchData.Phase.RUNNING;
        d.wait = 0;
        d.changed();
        Voices.forget();
        Guide.update(server, true);
        syncSoon();
        for (String p : Settings.get().problems) {
            tellStarter(server, d, Component.literal("chiride.json: " + p).withStyle(ChatFormatting.RED));
        }
        if (!Voices.present()) {
            tellStarter(server, d, Component.literal("Simple Voice Chat non c'è sul server: le risate non si sentono, si può solo accusare con Z.").withStyle(ChatFormatting.GOLD));
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            warn(server, d, p);
        }
    }

    public static @Nullable String stop(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase == MatchData.Phase.IDLE) {
            return "Non c'è niente da fermare.";
        }
        boolean panel = d.phase == MatchData.Phase.RUNNING && d.elapsed > 200;
        for (Member m : d.members) {
            m.serious(d.elapsed);
        }
        if (panel) {
            // the panel wants the last numbers
            sync(server, d);
        }
        Fx.all(server, Fx.STOPPED, Fx.NOBODY, panel ? 1 : 0, 0, "");
        ChiRide.LOG.info("The match is over after {}: {}", clock(d.elapsed), String.join(", ", ranking(d).stream().map(m -> m.name + " " + m.hearts + " hearts, " + m.laughs + " laughs").toList()));
        clean(server, d);
        bestIn = panel && best != null ? 70 : 0;
        d.phase = MatchData.Phase.IDLE;
        d.paused = false;
        d.changed();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            health(d, p);
        }
        sync(server, d);
        Guide.update(server, true);
        return null;
    }

    /** The ghosts get their bodies back, the voices are as they were. */
    private static void clean(MinecraftServer server, MatchData d) {
        Temptations.end(server, d, false);
        Var.reset();
        Voices.forget();
        for (Member m : d.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p != null) {
                Ghosts.restore(p, m);
            }
        }
        bestIn = 0;
    }

    public static @Nullable String pause(MinecraftServer server, boolean on) {
        MatchData d = MatchData.get(server);
        if (d.phase != MatchData.Phase.RUNNING && d.phase != MatchData.Phase.OPENING) {
            return "Non c'è una partita in corso.";
        }
        if (d.paused != on) {
            d.paused = on;
            d.changed();
            Voices.forget();
            Voices.speed(on ? 1.0F : Temptations.speed(d));
            Fx.all(server, Fx.PAUSED, Fx.NOBODY, on ? 1 : 0, 0, "");
            ChiRide.LOG.info("The match is {}", on ? "paused" : "going on");
            sync(server, d);
        }
        return null;
    }

    /** The dragon is dead: whoever still has hearts has won, the one with the most first. */
    public static void dragonDead(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase != MatchData.Phase.RUNNING) {
            return;
        }
        over(server, d, ranking(d).stream().filter(m -> !m.out).findFirst().orElse(null), true);
    }

    private static void over(MinecraftServer server, MatchData d, @Nullable Member winner, boolean dragon) {
        for (Member m : d.members) {
            m.serious(d.elapsed);
        }
        d.phase = MatchData.Phase.FINISHED;
        d.paused = false;
        d.winner = winner == null ? null : winner.id;
        d.dragon = dragon;
        d.changed();
        clean(server, d);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            health(d, p);
        }
        sync(server, d);
        Fx.all(server, Fx.VICTORY, winner == null ? Fx.NOBODY : winner.id, (int) (d.elapsed / 20), dragon ? 1 : 0, winner == null ? "" : winner.name);
        bestIn = best == null ? 0 : 170;
        ChiRide.LOG.info("It is over after {}: {} ({})", clock(d.elapsed), winner == null ? "nobody wins" : winner.name + " wins", dragon ? "the dragon is dead" : "the last serious person");
    }

    // ------------------------------------------------------------------ the best laugh

    static void keep(Member m, short[] clip, int percent) {
        // the clearest and the longest
        if (clip.length > 0 && (best == null || percent >= best.percent)) {
            best = new Best(m.id, m.name, clip, percent, System.nanoTime());
        }
    }

    private static void playBest(MinecraftServer server) {
        Best b = best;
        if (b == null) {
            return;
        }
        Fx.all(server, Fx.BEST, b.who, b.clip.length / 2400, 0, b.name);
        Voices.play(b.clip);
        ChiRide.LOG.info("The laugh of the day is {}'s", b.name);
    }

    // ------------------------------------------------------------------ who comes, who goes

    public static void joined(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        Member m = d.member(p.getUUID());
        if (m != null && m.out && d.phase == MatchData.Phase.RUNNING) {
            if (m.before.isEmpty()) {
                // he was not here when the VAR threw him out
                Ghosts.make(p, m);
            } else {
                Ghosts.again(p, m);
            }
        } else if (m != null && m.out) {
            Ghosts.restore(p, m);
        } else {
            Ghosts.leftover(p);
        }
        health(d, p);
        syncSoon();
    }

    public static void left(ServerPlayer p) {
        MICS.remove(p.getUUID());
        syncSoon();
    }

    /** What his voice chat is set to. */
    public static void microphone(ServerPlayer p, int how) {
        Integer before = MICS.put(p.getUUID(), how);
        MinecraftServer server = p.level().getServer();
        MatchData d = MatchData.get(server);
        if ((before == null || before != how) && (d.phase == MatchData.Phase.RUNNING || Trial.on())) {
            warn(server, d, p);
        }
        syncSoon();
    }

    /** His laughs would not be heard: whoever started the match has to know. */
    private static void warn(MinecraftServer server, MatchData d, ServerPlayer p) {
        String name = p.getGameProfile().name();
        String text = switch (MICS.getOrDefault(p.getUUID(), Net.MIC_OK)) {
            case Net.MIC_PUSH -> name + " ha il microfono su «premi per parlare»: le sue risate non si sentono. In Simple Voice Chat (tasto V, impostazioni) deve scegliere l'attivazione a voce.";
            case Net.MIC_MUTED -> name + " ha il microfono spento (tasto M di Simple Voice Chat).";
            case Net.MIC_NONE -> Voices.present() ? name + " non ha Simple Voice Chat, o l'ha spento: le sue risate non si sentono." : null;
            default -> null;
        };
        if (text != null && Voices.present()) {
            tellStarter(server, d, Component.literal("⚠ " + text).withStyle(ChatFormatting.GOLD));
        }
    }

    // ------------------------------------------------------------------ by hand

    public static @Nullable String setHearts(MinecraftServer server, ServerPlayer p, int hearts) {
        MatchData d = MatchData.get(server);
        Member m = d.member(p.getUUID());
        if (d.phase != MatchData.Phase.RUNNING || m == null) {
            return p.getGameProfile().name() + " non è in partita.";
        }
        if (hearts <= 0) {
            eliminate(server, d, m);
            return null;
        }
        if (m.out) {
            m.out = false;
            Ghosts.restore(p, m);
        }
        m.hearts = Math.min(20, hearts);
        d.changed();
        health(d, p);
        Fx.all(server, Fx.HEART, m.id, m.hearts, 0, m.name);
        sync(server, d);
        return null;
    }

    /** As if he had laughed (for the tests, and when the mod did not hear it). */
    public static @Nullable String condemn(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        Member m = d.member(p.getUUID());
        if (!d.running() || m == null || m.out) {
            return p.getGameProfile().name() + " non è in partita.";
        }
        laughed(server, d, p, m, Math.max(50, Voices.percent(m.id, 8.0F)), "by command");
        return null;
    }

    // ------------------------------------------------------------------ the file

    public static void settingsChanged(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        for (String p : Settings.get().problems) {
            tellStarter(server, d, Component.literal("chiride.json: " + p).withStyle(ChatFormatting.RED));
        }
        if (Settings.get().problems.isEmpty()) {
            tellStarter(server, d, Component.literal("chiride.json: riletto, tutto a posto.").withStyle(ChatFormatting.GREEN));
        }
        Guide.update(server, true);
        syncSoon();
    }

    /** To who started the match, or to the operators. */
    public static void tellStarter(MinecraftServer server, MatchData d, Component text) {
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

    /** The most serious first; who is out at the end, the last to go first. */
    public static List<Member> ranking(MatchData d) {
        List<Member> out = new ArrayList<>(d.members);
        out.sort(Comparator.comparing((Member m) -> m.out).thenComparingInt(m -> -m.hearts).thenComparingLong(m -> -m.outAt).thenComparingInt(m -> m.laughs));
        return out;
    }

    private static List<Net.Person> people(MinecraftServer server, MatchData d) {
        List<Net.Person> people = new ArrayList<>();
        if (d.phase == MatchData.Phase.IDLE) {
            if (Trial.on()) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    if (!p.isSpectator()) {
                        people.add(new Net.Person(p.getUUID(), p.getGameProfile().name(), Net.ONLINE | (mute(p.getUUID(), Trial.age() * 3L) ? Net.MUTE : 0), Settings.get().hearts, 0, 0, new Net.Score(Trial.heard(p.getUUID()), 0, 0, 0, 0, 0)));
                    }
                }
            }
            return people;
        }
        boolean costume = Settings.get().costume;
        for (Member m : d.members) {
            boolean online = server.getPlayerList().getPlayer(m.id) != null;
            int flags = (online ? Net.ONLINE : 0) | (m.out ? Net.OUT : 0) | (m.id.equals(d.winner) ? Net.WINNER : 0) | (online && !m.out && mute(m.id, d.elapsed) ? Net.MUTE : 0);
            people.add(new Net.Person(m.id, m.name, flags, m.hearts, costume ? Costume.pieces(m.out ? 0 : m.hearts, d.hearts) : 0, m.cards,
                    new Net.Score(m.laughs, m.forgiven, m.spied, m.wrong, m.calm, (int) (m.outAt / 20))));
        }
        return people;
    }

    /** Nothing will be heard of him ({@code since} = ticks he has been listened to: nobody has to speak at once). */
    private static boolean mute(UUID id, long since) {
        return Voices.present() && (MICS.getOrDefault(id, Net.MIC_OK) != Net.MIC_OK || since > 900 && !Voices.heard(id));
    }

    public static Net.State state(MinecraftServer server, MatchData d, @Nullable ServerPlayer to) {
        int flags = (d.paused ? Net.PAUSED : 0) | (Trial.on() ? Net.TRIAL : 0) | (Voices.hears() ? Net.VOICE : 0) | (Settings.get().accuse ? Net.ACCUSE : 0) | (d.dragon ? Net.DRAGON : 0);
        for (Temptation t : Temptation.values()) {
            flags |= Temptations.possible(t) ? 1 << 8 + t.ordinal() : 0;
        }
        return new Net.State(d.phase.ordinal(), flags, (int) d.elapsed, d.hearts, to == null ? 0 : Ghosts.wait(to, d), new Net.Tempt(d.tempt, d.temptLeft, Temptations.length()), people(server, d));
    }

    public static void sync(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.send(p, state(server, d, p));
        }
    }

    /** A sound where he is, heard {@code blocks} away. */
    public static void sound(ServerPlayer p, SoundEvent event, float blocks, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), event, SoundSource.PLAYERS, Math.max(1.0F, blocks / 16.0F), pitch);
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }
}
