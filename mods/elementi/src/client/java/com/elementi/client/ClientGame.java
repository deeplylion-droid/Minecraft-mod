package com.elementi.client;

import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.element.Power;
import com.elementi.game.MatchData;
import com.elementi.net.Net;
import com.elementi.rule.Rules;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** What the server says about the match, counted on between one packet and the next. */
public final class ClientGame {
    private ClientGame() {
    }

    private static Net.@Nullable GameState state;
    private static int since;

    public static void receive(Net.GameState s) {
        state = s;
        since = 0;
        MatchData.Phase p = phase();
        Rules.clientLocks = s.locks();
        Rules.clientPrices = s.prices();
        Rules.clientPlaying = (p == MatchData.Phase.RUNNING || p == MatchData.Phase.FINISHED) && !s.paused();
    }

    public static void clear() {
        state = null;
        since = 0;
        Rules.clientLocks = 0;
        Rules.clientPrices = 0;
        Rules.clientPlaying = false;
    }

    public static void tick() {
        since++;
    }

    public static Net.@Nullable GameState state() {
        return state;
    }

    public static MatchData.Phase phase() {
        return state == null ? MatchData.Phase.IDLE : MatchData.Phase.byId(state.phase());
    }

    public static boolean playing() {
        return phase() == MatchData.Phase.RUNNING || phase() == MatchData.Phase.FINISHED;
    }

    public static boolean paused() {
        return state != null && state.paused();
    }

    public static int elapsed() {
        return state == null ? 0 : state.elapsed() + (state.paused() || phase() != MatchData.Phase.RUNNING ? 0 : since);
    }

    /** Ticks to the next swap, or -1. */
    public static int next() {
        return state == null || state.next() < 0 ? -1 : Math.max(0, state.next() - (state.paused() ? 0 : since));
    }

    public static boolean on(Power p) {
        return state != null && (state.powers() & 1 << p.ordinal()) != 0;
    }

    public static List<Net.Person> people() {
        return state == null ? List.of() : state.people();
    }

    public static Net.@Nullable Person person(UUID id) {
        for (Net.Person p : people()) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return null;
    }

    /** What I am, while the match is on. */
    public static @Nullable Element mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null || !playing() ? null : ModData.element(mc.player);
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }
}
