package com.vincoli.client;

import com.vincoli.data.ModData;
import com.vincoli.game.MatchData;
import com.vincoli.net.Net;
import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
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
        Rules.clientJobs = s.jobs();
        Rules.clientPaused = s.paused();
    }

    public static void clear() {
        state = null;
        since = 0;
        Rules.clientJobs = 0;
        Rules.clientPaused = false;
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

    /** Ticks to the next change, or -1. */
    public static int next() {
        return state == null || state.next() < 0 ? -1 : Math.max(0, state.next() - (state.paused() ? 0 : since));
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

    /** What I have now (also in pause: it is still mine). */
    public static int mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null || mc.player.isSpectator() ? 0 : ModData.mask(mc.player);
    }

    /** Is this one in force for me, now? */
    public static boolean on(Vincolo v) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && Rules.has(mc.player, v);
    }

    public static boolean on(Player p, Vincolo v) {
        return Rules.has(p, v);
    }

    /** Who has this job and is here: "Mario e Luigi" (empty = nobody). */
    public static List<String> who(Vincolo v) {
        List<String> names = new ArrayList<>();
        for (Net.Person p : people()) {
            if (p.online() && v.in(p.mask())) {
                names.add(p.name());
            }
        }
        return names;
    }

    public static Component names(List<String> names, int colour) {
        return Component.literal(names.size() < 2 ? String.join("", names) : String.join(", ", names.subList(0, names.size() - 1)) + " e " + names.get(names.size() - 1)).withColor(colour);
    }

    public static float rope() {
        return state == null ? 8.0F : state.rope();
    }

    public static boolean mouse() {
        return state != null && state.mouse();
    }

    /** Two players on the same rope, both here and both with the constraint in force. */
    public record Tie(Player a, Player b) {
        public Player other(Player me) {
            return this.a == me ? this.b : this.a;
        }
    }

    public static List<Tie> ties() {
        Minecraft mc = Minecraft.getInstance();
        if (state == null || state.ties().isEmpty() || mc.level == null) {
            return List.of();
        }
        List<Tie> out = new ArrayList<>();
        for (int i = 0; i + 1 < state.ties().size(); i += 2) {
            Player a = mc.level.getPlayerByUUID(state.ties().get(i));
            Player b = mc.level.getPlayerByUUID(state.ties().get(i + 1));
            if (a != null && b != null && on(a, Vincolo.LEGATI) && on(b, Vincolo.LEGATI)) {
                out.add(new Tie(a, b));
            }
        }
        return out;
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }
}
