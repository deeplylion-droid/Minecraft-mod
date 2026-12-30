package com.vincoli.rule;

import com.vincoli.data.ModData;
import com.vincoli.game.MatchData;
import com.vincoli.vincolo.Action;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;

/** Who can do what, the same on the server and on the client (which is told what it cannot know by itself). */
public final class Rules {
    private Rules() {
    }

    /** What the server told this client: the jobs somebody has, and whether everything is in pause. */
    public static volatile int clientJobs;
    public static volatile boolean clientPaused;

    /** His constraints now: none in pause, in creative or as a spectator. */
    public static int mask(Player p) {
        if (p.isCreative() || p.isSpectator()) {
            return 0;
        }
        MinecraftServer server = p.level().getServer();
        boolean paused = server == null || p.level().isClientSide() ? clientPaused : MatchData.get(server).paused;
        return paused ? 0 : ModData.mask(p);
    }

    public static boolean has(Player p, Vincolo v) {
        return v.in(mask(p));
    }

    private static int jobs(Player p) {
        MinecraftServer server = p.level().getServer();
        return server == null || p.level().isClientSide() ? clientJobs : MatchData.get(server).jobs();
    }

    /**
     * May he do this? With tied hands nothing; without a job everything; with a job his own thing, and of the others only
     * the two of the fifth and the sixth player (using, opening) when nobody has them.
     */
    public static boolean can(Player p, Action a) {
        int mask = mask(p);
        if (Vincolo.MANI_LEGATE.in(mask)) {
            return false;
        }
        int mine = mask & Vincolo.JOBS;
        return mine == 0 || (mine & a.bit()) != 0 || !a.core && (jobs(p) & a.bit()) == 0;
    }
}
