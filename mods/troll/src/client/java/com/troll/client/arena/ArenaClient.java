package com.troll.client.arena;

import com.troll.Troll;
import com.troll.arena.Arena;
import com.troll.client.hud.Banners;
import com.troll.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The one-chunk arena as this client knows it (for the dimension the player is in). */
public final class ArenaClient {
    private ArenaClient() {
    }

    private static Net.@Nullable Arena state;
    private static boolean announced;
    private static boolean wet;

    public static void receive(Net.Arena s) {
        boolean first = state == null;
        state = s.on() ? s : null;
        Arena.clientArrows = s.on() && s.arrows();
        Walls.changed();
        if (s.on() && !announced) {
            announced = true;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null && mc.player.tickCount > 100) {
                // who was already here sees the walls come up (who joins finds them there)
                Walls.closing(mc.level.getGameTime());
            }
            Banners.show(new Banners.Banner(Troll.id("textures/gui/arena.png"), 32, 32, Component.translatable("troll.arena.title.on"),
                    Component.translatable("troll.arena.title.on.line"), 0x7FF0FF, 80));
        } else if (!s.on() && announced && !first) {
            announced = false;
            Banners.show(new Banners.Banner(Troll.id("textures/gui/arena.png"), 32, 32, Component.translatable("troll.arena.title.off"),
                    Component.translatable("troll.arena.title.off.line"), 0xB8FFC0, 70));
        }
        if (s.on() && s.water() && !wet) {
            Banners.show(new Banners.Banner(Troll.id("textures/gui/arena_acqua.png"), 32, 32, Component.translatable("troll.arena.title.water"),
                    Component.translatable("troll.arena.title.water.line"), 0x5FC8FF, 80));
        }
        wet = s.on() && s.water();
    }

    /** The arena around the player, or null. */
    public static Net.@Nullable Arena here() {
        return Minecraft.getInstance().level == null ? null : state;
    }

    public static void reset() {
        state = null;
        announced = false;
        wet = false;
        Arena.clientArrows = false;
        Walls.changed();
    }
}
