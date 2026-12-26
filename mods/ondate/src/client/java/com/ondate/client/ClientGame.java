package com.ondate.client;

import com.ondate.game.Phase;
import com.ondate.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/** The game as this client knows it: the last state from the server, with the countdown running on in between. */
public final class ClientGame {
    private ClientGame() {
    }

    private static Net.@Nullable GameState state;
    /** Client game time when the state arrived. */
    private static long at;

    public static void receive(Net.GameState s) {
        Minecraft mc = Minecraft.getInstance();
        Phase old = phase();
        state = s;
        at = mc.level == null ? 0L : mc.level.getGameTime();
        Sounds.phaseChanged(old, phase(), s);
    }

    public static void clear() {
        state = null;
        Sounds.stop();
        com.ondate.client.abyss.AbyssClient.clear();
    }

    public static Net.@Nullable GameState state() {
        return state;
    }

    public static Phase phase() {
        return state == null ? Phase.IDLE : Phase.byId(state.phase());
    }

    public static boolean paused() {
        return state != null && state.paused();
    }

    /** Ticks left of the countdown, now (with the partial tick). */
    public static float remaining(float partial) {
        if (state == null) {
            return 0.0F;
        }
        Minecraft mc = Minecraft.getInstance();
        float passed = mc.level == null || paused() ? 0.0F : mc.level.getGameTime() - at + partial;
        return Math.max(0.0F, state.remaining() - passed);
    }

    public static boolean is(int flag) {
        return state != null && (state.you() & flag) != 0;
    }

    public static BlockPos centre() {
        return state == null ? BlockPos.ZERO : BlockPos.of(state.centre());
    }
}
