package com.prigioni.client;

import com.prigioni.data.Side;
import com.prigioni.net.Net;
import com.prigioni.net.Sync;
import com.prigioni.prison.Complex;
import com.prigioni.server.Protection;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/** What the client knows of the two prisons (the last {@link Net.State} the server sent). */
public final class ClientState {
    private ClientState() {
    }

    private static Net.@Nullable State state;
    /** When it arrived (client ticks), to count down the bus between two packets. */
    private static long arrived;
    private static long ticks;

    public static void receive(Net.State s) {
        state = s;
        arrived = ticks;
        Protection.ClientComplex.set(s.built() ? new Complex(s.origin(), Direction.from2DDataValue(s.facing())) : null);
    }

    public static void tick() {
        ticks++;
    }

    public static boolean known() {
        return state != null;
    }

    public static boolean built() {
        return state != null && state.built();
    }

    public static int tier(Side side) {
        return get(state == null ? null : state.tiers(), side, 0);
    }

    public static long cash(Side side) {
        return state == null || state.cash().size() <= side.ordinal() ? 0L : state.cash().get(side.ordinal());
    }

    public static long earned(Side side) {
        return state == null || state.earned().size() <= side.ordinal() ? 0L : state.earned().get(side.ordinal());
    }

    public static int prisoners(Side side) {
        return get(state == null ? null : state.prisoners(), side, 0);
    }

    public static int capacity(Side side) {
        return get(state == null ? null : state.capacity(), side, 0);
    }

    public static int supers(Side side) {
        return get(state == null ? null : state.supers(), side, 0);
    }

    public static int anger(Side side) {
        return get(state == null ? null : state.anger(), side, 0);
    }

    public static int flags(Side side) {
        return get(state == null ? null : state.flags(), side, 0);
    }

    public static boolean flag(Side side, int f) {
        return (flags(side) & f) != 0;
    }

    /** The building in course, 0..1 (-1 none). */
    public static float progress(Side side) {
        return state == null || state.progress().size() <= side.ordinal() ? -1.0F : state.progress().get(side.ordinal());
    }

    /** Ticks to the bus (-1 none), counted down since the packet. */
    public static int eta(Side side) {
        int e = get(state == null ? null : state.eta(), side, -1);
        return e < 0 ? -1 : (int) Math.max(0L, e - (ticks - arrived));
    }

    public static int guards(Side side) {
        return get(state == null ? null : state.guards(), side, 0) / 1000;
    }

    public static int armedGuards(Side side) {
        return get(state == null ? null : state.guards(), side, 0) % 1000;
    }

    public static boolean building(Side side) {
        return flag(side, Sync.BUILDING);
    }

    private static int get(java.util.@Nullable List<Integer> list, Side side, int fallback) {
        return list == null || list.size() <= side.ordinal() ? fallback : list.get(side.ordinal());
    }

    public static void reset() {
        state = null;
        Protection.ClientComplex.set(null);
    }
}
