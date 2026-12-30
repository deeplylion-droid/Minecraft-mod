package com.canta.client;

import com.canta.ModSounds;
import com.canta.client.hud.ScreenFx;
import com.canta.game.ShowData;
import com.canta.net.Net;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

/** What the server says about the show, counted on between one packet and the next. */
public final class ClientShow {
    private ClientShow() {
    }

    private static Net.@Nullable State state;
    private static int since;
    private static Net.@Nullable Meter meter;
    private static int meterAge;
    /** Ticks since this client saw the light change (for the pop of the bar and the flash). */
    private static int lightAge = 1000;

    public static void receive(Net.State s) {
        boolean was = counts();
        boolean before = green();
        state = s;
        since = 0;
        if (counts() && (!was || green() != before)) {
            lightAge = 0;
            ScreenFx.light(green());
            if (green() || was) {
                // softer for her: she knows, and it must not come back through her microphone
                float volume = meSinger() ? 0.35F : 1.0F;
                Sounds.ui(green() ? ModSounds.GREEN : ModSounds.RED, green() ? 1.0F : 0.95F + (float) Math.random() * 0.1F, volume);
            }
        }
    }

    public static void receive(Net.Meter m) {
        meter = m;
        meterAge = 0;
    }

    public static void clear() {
        state = null;
        meter = null;
        since = 0;
        lightAge = 1000;
    }

    public static void tick() {
        since++;
        meterAge++;
        lightAge++;
    }

    public static Net.@Nullable State state() {
        return state;
    }

    public static ShowData.Phase phase() {
        return state == null ? ShowData.Phase.IDLE : ShowData.Phase.byId(state.phase());
    }

    public static boolean flag(int f) {
        return state != null && (state.flags() & f) != 0;
    }

    /** The light counts: the show is on, not in pause, and she is here. */
    public static boolean counts() {
        return phase() == ShowData.Phase.RUNNING && !flag(Net.PAUSED) && !flag(Net.WAITING);
    }

    public static boolean green() {
        return flag(Net.GREEN);
    }

    /** Red, and it counts. */
    public static boolean red() {
        return counts() && !green();
    }

    public static int lightAge() {
        return lightAge;
    }

    /** Ticks since the light changed, as the server counts them. */
    public static int since() {
        return state == null ? 0 : state.since() + (counts() ? since : 0);
    }

    public static int elapsed() {
        return state == null ? 0 : state.elapsed() + (counts() ? since : 0);
    }

    /** Ticks she has sung in all. */
    public static int sung() {
        return state == null ? 0 : state.singer().sung() + (counts() && green() ? since : 0);
    }

    public static boolean isSinger(UUID id) {
        return state != null && phase() != ShowData.Phase.IDLE && state.singer().id().equals(id);
    }

    public static boolean meSinger() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me != null && isSinger(me.getUUID());
    }

    public static String singer() {
        return state == null ? "" : state.singer().name();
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

    /** Does he have to stand still in the red? */
    public static boolean watched(Player p) {
        return !p.isSpectator() && !p.isCreative() && (!isSinger(p.getUUID()) || !flag(Net.SINGER_FREE));
    }

    /** In the red, with "blocca": my keys do nothing. */
    public static boolean blocked() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null || !flag(Net.BLOCK) || !red()) {
            return false;
        }
        GameType mode = mc.gameMode.getPlayerMode();
        return (mode == GameType.SURVIVAL || mode == GameType.ADVENTURE) && watched(mc.player);
    }

    /** What her microphone gives, or null when she is not being listened to. */
    public static Net.@Nullable Meter meter() {
        return meterAge < 12 ? meter : null;
    }

    public static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }
}
