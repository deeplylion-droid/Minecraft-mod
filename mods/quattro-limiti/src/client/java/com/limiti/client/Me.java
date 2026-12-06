package com.limiti.client;

import com.limiti.limit.Choice;
import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** The local player's limit. */
public final class Me {
    private Me() {
    }

    public static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    public static Choice choice() {
        LocalPlayer player = player();
        return player == null ? Choice.NONE : ModData.choice(player);
    }

    /** True if the local player has this limit (never in spectator or creative). */
    public static boolean has(Limit limit) {
        LocalPlayer player = player();
        return player != null && !player.isCreative() && ModData.has(player, limit);
    }

    public static long now() {
        LocalPlayer player = player();
        return player == null ? 0 : player.level().getGameTime();
    }
}
