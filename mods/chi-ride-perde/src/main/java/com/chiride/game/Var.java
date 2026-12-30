package com.chiride.game;

import com.chiride.ChiRide;
import com.chiride.config.Settings;
import com.chiride.net.Fx;
import com.chiride.net.Net;
import com.chiride.voice.Voices;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The video referee of football, for laughs: everybody hears the recording again and votes with Z. When the mod heard the
 * laugh the heart is already gone and the votes give it back; when a player accuses another the votes take it.
 */
public final class Var {
    private Var() {
    }

    /** Ticks between the opening of the screen and the recording. */
    public static final int LEAD = 24;
    /** Ticks after a laugh before its recording is cut: the laugh has to come out first. */
    private static final int BREATH = 30;
    /** Ticks the verdict stays on the screen before another case. */
    private static final int STAMP = 44;
    /** Seconds of the recordings. */
    private static final float CLIP = 4.0F;
    private static final float EVIDENCE = 7.0F;
    /** Cases that wait their turn: after that a laugh is a laugh and nobody votes. */
    private static final int MOST = 3;
    /** Seconds between two accusations of the same player. */
    private static final int REST = 20;

    private static final class Trialled {
        final UUID who;
        final @Nullable UUID accuser;
        int breath;
        short[] clip = new short[0];
        int percent;
        // when it is open
        int age;
        int play;
        int vote;
        int needed;
        boolean voting;
        final Set<UUID> votes = new HashSet<>();
        int verdict = -1;

        Trialled(UUID who, @Nullable UUID accuser, int breath, int percent) {
            this.who = who;
            this.accuser = accuser;
            this.breath = breath;
            this.percent = percent;
        }
    }

    private static final Deque<Trialled> WAITING = new ArrayDeque<>();
    private static @Nullable Trialled now;
    private static final Map<UUID, Long> ACCUSED = new HashMap<>();

    static void reset() {
        WAITING.clear();
        now = null;
        ACCUSED.clear();
    }

    /** Is there a laugh of his to be judged still? */
    static boolean about(UUID who) {
        return now != null && now.verdict < 0 && now.who.equals(who) || WAITING.stream().anyMatch(c -> c.who.equals(who));
    }

    /** Is the screen open, or about to be? */
    static boolean busy() {
        return now != null || !WAITING.isEmpty();
    }

    // ------------------------------------------------------------------ the cases

    /** The mod heard a laugh (the heart is already gone). */
    static void heard(MinecraftServer server, MatchData d, Member m, int percent) {
        Settings s = Settings.get();
        boolean show = s.replay && Voices.present() || s.voteSeconds > 0.0 && voters(server, d, m.id) > 0;
        if (!show || WAITING.size() >= MOST) {
            if (m.hearts <= 0) {
                Match.eliminate(server, d, m);
            }
            return;
        }
        WAITING.addLast(new Trialled(m.id, null, BREATH, percent));
    }

    /** "He laughed!" */
    public static void accuse(ServerPlayer by, UUID who) {
        MinecraftServer server = by.level().getServer();
        MatchData d = MatchData.get(server);
        Member a = d.member(by.getUUID());
        Member m = d.member(who);
        if (!d.running() || !Settings.get().accuse || a == null || a.out || m == null || m.out || m.hearts <= 0 || m == a || server.getPlayerList().getPlayer(who) == null) {
            return;
        }
        if (busy()) {
            Fx.to(by, Fx.CANNOT, Fx.NOBODY, 1, 0, "");
            return;
        }
        long left = REST - (d.elapsed - ACCUSED.getOrDefault(a.id, -100000L)) / 20;
        if (left > 0 && left <= REST) {
            Fx.to(by, Fx.CANNOT, Fx.NOBODY, 2, (int) left, "");
            return;
        }
        ACCUSED.put(a.id, d.elapsed);
        Trialled c = new Trialled(who, a.id, 1, Voices.percent(who, EVIDENCE));
        c.clip = Settings.get().replay ? Voices.tape(who, EVIDENCE) : c.clip;
        ChiRide.LOG.info("{} accuses {} ({} %)", a.name, m.name, c.percent);
        WAITING.addLast(c);
    }

    /** An operator says that he did not laugh. True: the heart came back this way. */
    public static boolean pardon(MinecraftServer server, UUID who) {
        MatchData d = MatchData.get(server);
        Trialled c = now;
        if (c == null || c.accuser != null || c.verdict >= 0 || !c.who.equals(who)) {
            c = WAITING.stream().filter(x -> x.accuser == null && x.who.equals(who)).findFirst().orElse(null);
            if (c == null) {
                return false;
            }
            WAITING.remove(c);
            Member m = d.member(who);
            if (m != null) {
                innocent(server, d, m);
            }
            return true;
        }
        decide(server, d, c, true, true);
        return true;
    }

    public static void vote(ServerPlayer p) {
        Trialled c = now;
        MinecraftServer server = p.level().getServer();
        MatchData d = MatchData.get(server);
        if (c == null || !c.voting || c.verdict >= 0 || !d.running() || d.member(p.getUUID()) == null || p.getUUID().equals(c.who) || !c.votes.add(p.getUUID())) {
            return;
        }
        votes(server, c);
    }

    private static void votes(MinecraftServer server, Trialled c) {
        for (ServerPlayer x : server.getPlayerList().getPlayers()) {
            Fx.to(x, Fx.VOTES, c.who, c.votes.size(), c.votes.contains(x.getUUID()) ? 1 : 0, "");
        }
    }

    private static int voters(MinecraftServer server, MatchData d, UUID who) {
        return (int) server.getPlayerList().getPlayers().stream().filter(p -> !p.getUUID().equals(who) && d.member(p.getUUID()) != null).count();
    }

    // ------------------------------------------------------------------ the tick

    static void tick(MinecraftServer server, MatchData d) {
        Settings s = Settings.get();
        for (Trialled c : WAITING) {
            if (c.breath > 0 && --c.breath == 0 && c.accuser == null && s.replay) {
                c.clip = Voices.tape(c.who, CLIP);
                c.percent = Math.max(c.percent, Voices.percent(c.who, 4.0F));
            }
        }
        if (now == null) {
            Trialled c = WAITING.peekFirst();
            if (c != null && c.breath <= 0) {
                WAITING.removeFirst();
                Member m = d.member(c.who);
                if (m != null && !m.out) {
                    open(server, d, c);
                }
            }
            return;
        }
        Trialled c = now;
        c.age++;
        if (c.verdict >= 0) {
            if (++c.verdict > STAMP) {
                now = null;
            }
            return;
        }
        if (c.age == LEAD && c.play > 0) {
            Voices.play(c.clip);
        }
        boolean heard = c.age > LEAD + c.play + 8;
        boolean enough = c.voting && c.votes.size() >= c.needed;
        if (heard && (enough || c.age >= c.vote)) {
            decide(server, d, c, enough, false);
        }
    }

    private static void open(MinecraftServer server, MatchData d, Trialled c) {
        Settings s = Settings.get();
        int voters = voters(server, d, c.who);
        c.needed = voters / 2 + 1;
        // between two players the accuser cannot be the judge as well: the mod decides
        c.voting = s.voteSeconds > 0.0 && voters > 0 && (c.accuser == null || voters > 1);
        if (c.accuser != null) {
            c.votes.add(c.accuser);
        }
        c.play = Voices.present() ? c.clip.length / 2400 : 0;
        c.vote = Math.max(c.voting ? (int) Math.round(s.voteSeconds * 20.0) : 40, LEAD + c.play + (c.voting ? 40 : 14));
        now = c;
        Net.sendAll(server, new Net.Case(c.who, c.accuser == null ? Fx.NOBODY : c.accuser, c.percent, c.play, c.voting ? c.vote : 0, c.voting ? c.needed : 0, Voices.shape(c.clip, 96)));
        votes(server, c);
    }

    private static void innocent(MinecraftServer server, MatchData d, Member m) {
        m.forgiven++;
        m.laughs--;
        Voices.lesson(m.id, 0.6F);
        Match.giveBack(d, server.getPlayerList().getPlayer(m.id), m);
    }

    private static void decide(MinecraftServer server, MatchData d, Trialled c, boolean enough, boolean pardon) {
        c.verdict = 0;
        Member m = d.member(c.who);
        if (m == null) {
            return;
        }
        ServerPlayer p = server.getPlayerList().getPlayer(m.id);
        boolean guilty = c.accuser == null ? !pardon && !(c.voting && enough) : c.voting ? enough : c.percent >= 50;
        if (guilty) {
            Match.keep(m, c.clip, c.percent);
        }
        ChiRide.LOG.info("VAR: {} is {} ({} votes of {}, {} %)", m.name, guilty ? "guilty" : "innocent", c.votes.size(), c.needed, c.percent);
        Fx.all(server, Fx.VERDICT, m.id, guilty ? 1 : 0, c.votes.size(), m.name);
        if (c.accuser == null) {
            if (!guilty) {
                innocent(server, d, m);
            }
        } else {
            Member a = d.member(c.accuser);
            if (guilty) {
                m.laughs++;
                m.laughed(d.elapsed);
                if (c.percent < 60) {
                    Voices.lesson(m.id, -0.5F);
                }
                Match.take(d, p, m);
                if (a != null) {
                    a.spied++;
                }
            } else if (a != null && !a.out) {
                a.wrong++;
                int most = Settings.get().cards;
                boolean red = most > 0 && ++a.cards >= most;
                int cards = a.cards;
                if (red) {
                    a.cards = 0;
                    Match.take(d, server.getPlayerList().getPlayer(a.id), a);
                }
                if (most > 0) {
                    Fx.all(server, Fx.CARD, a.id, cards, red ? 1 : 0, a.name);
                }
                if (a.hearts <= 0) {
                    Match.eliminate(server, d, a);
                }
            }
        }
        if (m.hearts <= 0 && d.phase == MatchData.Phase.RUNNING && WAITING.stream().noneMatch(x -> x.who.equals(m.id) && x.accuser == null)) {
            Match.eliminate(server, d, m);
        }
        Match.sync(server, d);
    }
}
