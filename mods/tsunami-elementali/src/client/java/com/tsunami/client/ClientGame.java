package com.tsunami.client;

import com.tsunami.bunker.Upgrade;
import com.tsunami.element.Element;
import com.tsunami.game.Phase;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import com.tsunami.net.Net;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/** What the server told this client about the game: the tsunami (and the bunker) and the team. */
public final class ClientGame {
    private ClientGame() {
    }

    public static WaveState wave = WaveState.NONE;
    public static Net.TeamState team = new Net.TeamState(List.of(0, 0, 0, 0, 0), 0L, 0, 0, 0, List.of(), 0, 0);

    public static void reset() {
        wave = WaveState.NONE;
        team = new Net.TeamState(List.of(0, 0, 0, 0, 0), 0L, 0, 0, 0, List.of(), 0, 0);
    }

    /** The client's game time with the partial tick. */
    public static float now(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0.0F : mc.level.getGameTime() + partial;
    }

    public static float now() {
        return now(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    public static boolean inOverworld() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == Level.OVERWORLD;
    }

    public static Phase phase() {
        return wave.phaseEnum();
    }

    /** The element of the tsunami in course (or the next one, during the calm); null when none. */
    public static Element element() {
        return Element.byIndex(wave.element());
    }

    public static boolean has(Upgrade u) {
        return (team.upgrades() & u.bit()) != 0;
    }

    public static boolean building(Upgrade u) {
        return team.building().contains(u.id);
    }

    /** Is the camera under the element now (outside the dome, or inside a broken one)? */
    public static boolean submerged(double x, double y, double z, float now) {
        if (!inOverworld() || !wave.hasBunker() || wave.element() < 0) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        double ground = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z));
        return WaveMath.submerged(wave, x, y, z, now, ground);
    }
}
