package com.troll.client;

import com.troll.config.TrollConfig;
import com.troll.data.ModData;
import com.troll.data.Status;
import com.troll.power.Power;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** What this client knows: the character file the server sent, and quick ways to ask about the local player. */
public final class ClientState {
    private ClientState() {
    }

    /** The king's name, colours and powers, as in the server's config/troll/troll.json. */
    public static TrollConfig config = TrollConfig.defaults();

    public static void reset() {
        config = TrollConfig.defaults();
    }

    public static LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    public static long now() {
        LocalPlayer p = me();
        return p == null ? 0L : p.level().getGameTime();
    }

    public static float time(float partial) {
        return now() + partial;
    }

    public static boolean amKing() {
        LocalPlayer p = me();
        return p != null && ModData.isKing(p);
    }

    public static boolean amImmune() {
        LocalPlayer p = me();
        return p != null && ModData.immune(p);
    }

    public static Status status() {
        LocalPlayer p = me();
        return p == null ? Status.NONE : ModData.status(p);
    }

    /** Ticks until the power is ready again (0 = ready). */
    public static long cooling(Power power) {
        LocalPlayer p = me();
        return p == null ? 0L : Math.max(0L, ModData.readyAt(p, power.ordinal()) - now());
    }

    public static int color() {
        return 0xFF000000 | config.color();
    }

    public static int color2() {
        return 0xFF000000 | config.color2();
    }
}
