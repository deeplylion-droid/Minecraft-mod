package com.ondate.server;

import com.ondate.abyss.Abyss;
import com.ondate.abyss.AbyssData;
import com.ondate.game.Game;
import com.ondate.game.GameData;
import com.ondate.scenario.Scenario;
import com.ondate.scenario.Scenarios;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * What the director's buttons and commands do in the game that is running now: the waves around the bunker ({@link Game}) or the
 * house that sinks ({@link Abyss}). Every method returns an error to show, or null.
 */
public final class Director {
    private Director() {
    }

    public static @Nullable String next(MinecraftServer server) {
        return Abyss.running(server) ? Abyss.next(server) : Game.next(server);
    }

    public static @Nullable String pause(MinecraftServer server, boolean pause) {
        return Abyss.running(server) ? Abyss.pause(server, pause) : Game.pause(server, pause);
    }

    public static boolean paused(MinecraftServer server) {
        return Abyss.running(server) ? AbyssData.get(server).paused : GameData.get(server).paused;
    }

    public static @Nullable String boss(MinecraftServer server) {
        return Abyss.running(server) ? Abyss.boss(server) : Game.boss(server);
    }

    public static @Nullable String stop(MinecraftServer server) {
        return Abyss.running(server) ? Abyss.stop(server, null) : Game.stop(server, null);
    }

    public static @Nullable String addTime(MinecraftServer server, int seconds) {
        return Abyss.running(server) ? Abyss.addTime(server, seconds) : Game.addTime(server, seconds);
    }

    public static @Nullable String jump(MinecraftServer server, int number) {
        return Abyss.running(server) ? Abyss.jump(server, number) : Game.jump(server, number);
    }

    public static @Nullable String centre(MinecraftServer server, ServerLevel level, BlockPos pos) {
        return Abyss.running(server) ? "Qui il centro è la piattaforma: non si sposta." : Game.centre(server, level, pos);
    }

    /** The scenario of the game that is running, or the one chosen for the next. */
    public static @Nullable Scenario scenario(MinecraftServer server) {
        GameData g = GameData.get(server);
        Scenario s = Abyss.running(server) ? Scenarios.get(AbyssData.get(server).scenario) : Scenarios.get(g.phase.running() ? g.scenario : g.selected);
        return s == null ? Scenarios.preferred() : s;
    }
}
