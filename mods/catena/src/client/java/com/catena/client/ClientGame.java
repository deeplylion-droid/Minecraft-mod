package com.catena.client;

import com.catena.game.Colour;
import com.catena.game.MatchData;
import com.catena.mishap.Mishap;
import com.catena.net.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** What the server says about the race and the chains, counted on between one packet and the next. */
public final class ClientGame {
    private ClientGame() {
    }

    /** A piece of chain between two players this client sees. */
    public record Link(Player a, Player b, int colour, boolean temporary) {
        public Player other(Player p) {
            return p == this.a ? this.b : this.a;
        }

        public boolean has(Player p) {
            return p == this.a || p == this.b;
        }
    }

    private static final Net.Chains NONE = new Net.Chains(List.of(), 6.0F, 6.0F, false);
    private static Net.Chains chains = NONE;
    private static Net.@Nullable GameState state;
    private static int since;
    private static List<Link> links = List.of();

    public static void receive(Net.Chains c) {
        chains = c;
        refresh(Minecraft.getInstance());
    }

    public static void receive(Net.GameState s) {
        state = s;
        since = 0;
    }

    public static void clear() {
        chains = NONE;
        state = null;
        links = List.of();
        since = 0;
    }

    public static void tick(Minecraft mc) {
        since++;
        refresh(mc);
    }

    private static void refresh(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || chains.ties().isEmpty()) {
            links = List.of();
            return;
        }
        List<Link> out = new ArrayList<>();
        for (Net.Tie t : chains.ties()) {
            Player a = level.getPlayerByUUID(t.a());
            Player b = level.getPlayerByUUID(t.b());
            if (a != null && b != null && !a.isSpectator() && !b.isSpectator()) {
                out.add(new Link(a, b, t.colour(), t.temporary()));
            }
        }
        links = out;
    }

    public static Net.Chains chains() {
        return chains;
    }

    /** The chains with both ends in sight. */
    public static List<Link> links() {
        return links;
    }

    public static List<Link> of(Player p) {
        List<Link> out = new ArrayList<>(2);
        for (Link l : links) {
            if (l.has(p)) {
                out.add(l);
            }
        }
        return out;
    }

    /** Is there a chain on this player, seen or not? */
    public static boolean chained(UUID id) {
        for (Net.Tie t : chains.ties()) {
            if (t.a().equals(id) || t.b().equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** Who is chained to {@code id} now (in this dimension or not). */
    public static List<UUID> mates(UUID id) {
        List<UUID> out = new ArrayList<>(2);
        for (Net.Tie t : chains.ties()) {
            if (t.a().equals(id)) {
                out.add(t.b());
            } else if (t.b().equals(id)) {
                out.add(t.a());
            }
        }
        return out;
    }

    public static Net.@Nullable GameState state() {
        return state;
    }

    public static MatchData.Phase phase() {
        return state == null ? MatchData.Phase.IDLE : MatchData.Phase.values()[Math.max(0, Math.min(MatchData.Phase.values().length - 1, state.phase()))];
    }

    public static boolean running() {
        return phase() == MatchData.Phase.RUNNING;
    }

    public static int elapsed() {
        return state == null ? 0 : state.elapsed() + (state.paused() || !running() ? 0 : since);
    }

    /** The mishap going on (not while the roulette spins). */
    public static @Nullable Mishap mishap() {
        return state == null || !running() || state.spin() > 0 ? null : Mishap.byOrdinal(state.mishap());
    }

    public static int mishapLeft() {
        return state == null ? 0 : Math.max(0, state.left() - (state.paused() ? 0 : since));
    }

    public static int mishapTotal() {
        return state == null ? 1 : Math.max(1, state.total());
    }

    public static Net.@Nullable Team team(UUID id) {
        if (state != null) {
            for (Net.Team t : state.teams()) {
                for (Net.Person p : t.people()) {
                    if (p.id().equals(id)) {
                        return t;
                    }
                }
            }
        }
        return null;
    }

    public static Net.@Nullable Team team(int id) {
        if (state != null) {
            for (Net.Team t : state.teams()) {
                if (t.id() == id) {
                    return t;
                }
            }
        }
        return null;
    }

    public static Net.@Nullable Team mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? null : team(mc.player.getUUID());
    }

    /** The couple that is ahead of all the others (its chain is gold), or -1. */
    public static int leader() {
        if (state == null || !running() || state.teams().size() < 2) {
            return -1;
        }
        int best = -1;
        int most = 0;
        boolean tie = false;
        for (Net.Team t : state.teams()) {
            if (t.current() > most) {
                most = t.current();
                best = t.id();
                tie = false;
            } else if (t.current() == most) {
                tie = true;
            }
        }
        return tie ? -1 : best;
    }

    /** 0xRRGGBB of a couple (-1 = everybody's chain). */
    public static int rgb(int couple) {
        return couple < 0 ? 0xE8E2D4 : Colour.of(couple).rgb;
    }

    public static String name(UUID id) {
        if (state != null) {
            for (Net.Team t : state.teams()) {
                for (Net.Person p : t.people()) {
                    if (p.id().equals(id)) {
                        return p.name();
                    }
                }
            }
        }
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.level == null ? null : mc.level.getPlayerByUUID(id);
        return p == null ? "?" : p.getGameProfile().name();
    }
}
