package com.catena.chain;

import com.catena.config.Settings;
import com.catena.game.Couple;
import com.catena.game.MatchData;
import com.catena.game.Member;
import com.catena.mishap.Mishap;
import com.catena.net.Net;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The pieces of chain that exist now: between the members of every couple, unless a mishap changes them. The server
 * works them out and tells the clients, which pull their own player and draw them.
 */
public final class Chains {
    private Chains() {
    }

    /** Length of the chain during "Catena corta". */
    public static final double SHORT = 2.0;
    /** How much farther than its length the rubber chain stretches. */
    public static final double STRETCH = 1.8;

    /** A piece of chain between two online players. */
    public record Link(ServerPlayer a, ServerPlayer b, int colour, boolean temporary) {
        public ServerPlayer other(ServerPlayer p) {
            return p == this.a ? this.b : this.a;
        }

        public boolean has(ServerPlayer p) {
            return p == this.a || p == this.b;
        }
    }

    private static Net.Chains sent;
    private static int resend;

    public static void reset() {
        sent = null;
    }

    /** Here and able to be chained (dead players too: they are chained to the other until they come back). */
    public static boolean usable(ServerPlayer p) {
        return p != null && !p.isSpectator() && !p.isRemoved() && !p.wonGame;
    }

    public static ServerPlayer player(MinecraftServer server, UUID id) {
        return server.getPlayerList().getPlayer(id);
    }

    public static double length(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        return d.active() == Mishap.SHORT ? SHORT : normalLength(d);
    }

    public static double normalLength(MatchData d) {
        return d.length > 0.0 ? d.length : Settings.get().length;
    }

    /** The most two players can be apart now. */
    public static double reach(MinecraftServer server) {
        double l = length(server);
        return MatchData.get(server).active() == Mishap.RUBBER ? l * STRETCH : l;
    }

    /** Every chain as the list of who is on it, in order. */
    private static List<List<UUID>> lines(MatchData d, List<Integer> colours) {
        List<List<UUID>> out = new ArrayList<>();
        if (!d.chained()) {
            return out;
        }
        Mishap m = d.active();
        if (m == Mishap.DIVORCE) {
            return out;
        }
        if ((m == Mishap.SWAP || m == Mishap.PILE) && !d.chains.isEmpty()) {
            for (List<UUID> line : d.chains) {
                out.add(line);
                Couple c = d.coupleOf(line.get(0));
                colours.add(m == Mishap.PILE || c == null ? -1 : c.id);
            }
            return out;
        }
        for (Couple c : d.couples) {
            if (c.winner) {
                // the winners are free
                continue;
            }
            List<UUID> line = new ArrayList<>();
            for (Member mm : c.members) {
                line.add(mm.id);
            }
            out.add(line);
            colours.add(c.id);
        }
        return out;
    }

    public static List<Link> active(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        List<Link> links = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        List<List<UUID>> lines = lines(d, colours);
        for (int i = 0; i < lines.size(); i++) {
            ServerPlayer before = null;
            for (UUID id : lines.get(i)) {
                ServerPlayer p = player(server, id);
                if (!usable(p)) {
                    // who is away leaves a gap: the others stay chained to each other
                    continue;
                }
                if (before != null) {
                    links.add(new Link(before, p, colours.get(i), !d.chains.isEmpty()));
                }
                before = p;
            }
        }
        return links;
    }

    public static List<ServerPlayer> mates(ServerPlayer p) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Link l : active(p.level().getServer())) {
            if (l.has(p)) {
                out.add(l.other(p));
            }
        }
        return out;
    }

    /** Everybody on the same chain as {@code p}, him first. */
    public static List<ServerPlayer> group(ServerPlayer p) {
        List<Link> links = active(p.level().getServer());
        Set<ServerPlayer> seen = new LinkedHashSet<>();
        ArrayDeque<ServerPlayer> todo = new ArrayDeque<>();
        todo.add(p);
        while (!todo.isEmpty()) {
            ServerPlayer q = todo.poll();
            if (!seen.add(q)) {
                continue;
            }
            for (Link l : links) {
                if (l.has(q) && !seen.contains(l.other(q))) {
                    todo.add(l.other(q));
                }
            }
        }
        return new ArrayList<>(seen);
    }

    /** Tells the clients when something changed (and every few seconds, for who was not listening). */
    public static void sync(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        List<Net.Tie> ties = new ArrayList<>();
        for (Link l : active(server)) {
            ties.add(new Net.Tie(l.a().getUUID(), l.b().getUUID(), l.colour(), l.temporary()));
        }
        Mishap m = d.active();
        Net.Chains now = new Net.Chains(ties, (float) length(server), (float) reach(server), m == Mishap.SHOCK);
        if (!now.equals(sent) || ++resend >= 100) {
            resend = 0;
            sent = now;
            Net.sendAll(server, now);
        }
    }

    public static void sendTo(ServerPlayer p) {
        if (sent != null) {
            Net.send(p, sent);
        }
    }
}
