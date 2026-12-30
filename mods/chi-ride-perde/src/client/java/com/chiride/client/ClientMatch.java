package com.chiride.client;

import com.chiride.game.MatchData;
import com.chiride.game.Temptation;
import com.chiride.net.Net;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/** What the server says about the match, counted on between one packet and the next. */
public final class ClientMatch {
    private ClientMatch() {
    }

    private static Net.@Nullable State state;
    private static int since;
    /** How near each is to laughing (0-1), as it is drawn and a tick before; who is talking. */
    private static final Map<UUID, float[]> METERS = new HashMap<>();
    /** Ticks since this client saw the temptation begin. */
    private static int temptAge;
    /** Each temptation has its own sound this many ticks after the drum roll begins. */
    public static final int SOUND_AT = 24;
    private static int lastTempt = -1;

    public static void receive(Net.State s) {
        state = s;
        since = 0;
        if (s.tempt().kind() != lastTempt) {
            lastTempt = s.tempt().kind();
            temptAge = 0;
        }
    }

    public static void receive(Net.Meters m) {
        List<Net.Person> people = people();
        for (int i = 0; i < people.size() && i < m.values().length; i++) {
            float[] f = METERS.computeIfAbsent(people.get(i).id(), x -> new float[4]);
            f[2] = (m.values()[i] & 127) / 100.0F;
            f[3] = (m.values()[i] & 128) != 0 ? 1.0F : 0.0F;
        }
    }

    public static void clear() {
        state = null;
        since = 0;
        METERS.clear();
        lastTempt = -1;
        temptAge = 0;
    }

    public static void tick() {
        since++;
        temptAge++;
        boolean on = counts() || flag(Net.TRIAL);
        for (float[] f : METERS.values()) {
            f[1] = f[0];
            f[0] += ((on ? f[2] : 0.0F) - f[0]) * 0.45F;
        }
    }

    public static Net.@Nullable State state() {
        return state;
    }

    public static MatchData.Phase phase() {
        return state == null ? MatchData.Phase.IDLE : MatchData.Phase.byId(state.phase());
    }

    public static boolean flag(int f) {
        return state != null && (state.flags() & f) != 0;
    }

    /** Laughing costs a heart now. */
    public static boolean counts() {
        return phase() == MatchData.Phase.RUNNING && !flag(Net.PAUSED);
    }

    public static int elapsed() {
        return state == null ? 0 : state.elapsed() + (counts() ? since : 0);
    }

    /** Hearts of everybody at the beginning. */
    public static int hearts() {
        return state == null ? 10 : state.hearts();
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

    public static String name(UUID id) {
        Net.Person p = person(id);
        return p == null ? "?" : p.name();
    }

    public static Net.@Nullable Person me() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? null : person(p.getUUID());
    }

    /** I have no hearts left and the match goes on: a ghost clown. */
    public static boolean ghost() {
        Net.Person p = me();
        return p != null && p.is(Net.OUT) && phase() == MatchData.Phase.RUNNING;
    }

    public static float meter(UUID id, float partial) {
        float[] f = METERS.get(id);
        return f == null ? 0.0F : f[1] + (f[0] - f[1]) * partial;
    }

    public static boolean talks(UUID id) {
        float[] f = METERS.get(id);
        return f != null && f[3] > 0.0F;
    }

    /** The temptation that is on. */
    public static @Nullable Temptation tempt() {
        return state == null || !counts() ? null : Temptation.byId(state.tempt().kind());
    }

    public static boolean tempted(Temptation t) {
        return tempt() == t;
    }

    public static int temptLeft() {
        return state == null ? 0 : Math.max(0, state.tempt().left() - (counts() ? since : 0));
    }

    public static int temptAll() {
        return state == null ? 1 : Math.max(1, state.tempt().all());
    }

    /** 0-1 while it comes: from the tick {@code from} after it was called, for {@code ticks} (the drum roll comes first). */
    public static float temptIn(float partial, int from, int ticks) {
        return Math.clamp((temptAge + partial - from) / ticks, 0.0F, 1.0F);
    }

    /** The heads blow up with their sound: 24 ticks after the call, full size after 24 more. */
    public static float heads(float partial) {
        return temptIn(partial, SOUND_AT, 24);
    }

    /** Ticks before I, a ghost, can call another temptation. */
    public static int ghostWait() {
        return state == null ? 0 : Math.max(0, state.ghost() - (counts() ? since : 0));
    }

    /** Can a ghost call this one (the file, the voice chat)? */
    public static boolean possible(Temptation t) {
        return state != null && (state.flags() >> 8 & 1 << t.ordinal()) != 0;
    }

    /** Of all the pieces of the clown, how many are on him. */
    public static int pieces(UUID id) {
        Net.Person p = person(id);
        return p == null || phase() == MatchData.Phase.IDLE ? 0 : p.pieces();
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }
}
