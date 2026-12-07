package com.natale.client;

import com.natale.role.Choice;
import com.natale.role.ModData;
import com.natale.role.Role;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/** The local player and their role. */
public final class Me {
    private Me() {
    }

    public static @Nullable LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    public static Choice choice() {
        LocalPlayer player = player();
        return player == null ? Choice.NONE : ModData.choice(player);
    }

    public static @Nullable Role role() {
        LocalPlayer player = player();
        return player == null ? null : ModData.role(player);
    }

    public static long now() {
        LocalPlayer player = player();
        return player == null ? 0 : player.level().getGameTime();
    }
}
