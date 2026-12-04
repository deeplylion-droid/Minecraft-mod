package com.naufraghi.client.hud;

import com.naufraghi.ModSounds;
import com.naufraghi.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Somebody blew the conch horn: for twenty seconds, at the top of the screen, their name with an
 * arrow towards them (relative to where you look) and the distance.
 */
public final class PingHud {
    private PingHud() {
    }

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static final long SHOWN_MS = 20000L;

    private record Ping(String name, Vec3 at, long until) {
    }

    private static final List<Ping> PINGS = new ArrayList<>();

    public static void receive(Net.Ping p) {
        PINGS.removeIf(x -> x.name.equals(p.name()));
        PINGS.add(new Ping(p.name(), new Vec3(p.x(), p.y(), p.z()), System.currentTimeMillis() + SHOWN_MS));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PING, 1.0F, 0.8F));
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (PINGS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden()) {
            return;
        }
        long now = System.currentTimeMillis();
        int y = 6;
        for (Iterator<Ping> it = PINGS.iterator(); it.hasNext(); ) {
            Ping p = it.next();
            if (now > p.until) {
                it.remove();
                continue;
            }
            Vec3 d = p.at.subtract(mc.player.position());
            double dist = Math.sqrt(d.x * d.x + d.z * d.z);
            float bearing = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
            float rel = Mth.wrapDegrees(bearing - mc.player.getYRot());
            int idx = Math.floorMod(Math.round(rel / 45.0F), 8);
            Component text = Component.translatable("naufraghi.ping", p.name, ARROWS[idx], (int) dist);
            float left = (p.until - now) / 1000.0F;
            float pulse = 0.75F + 0.25F * Mth.sin(now / 160.0F);
            int alpha = (int) (255 * Math.min(1.0F, left / 2.0F) * (left > SHOWN_MS / 1000.0F - 3.0F ? pulse : 1.0F));
            int w = mc.font.width(text);
            int x = (g.guiWidth() - w) / 2;
            g.fill(x - 4, y - 2, x + w + 4, y + 10, ARGB.color(alpha / 3, 0, 0, 0));
            g.text(mc.font, text, x, y, ARGB.color(Math.max(8, alpha), 255, 214, 90), true);
            y += 13;
        }
    }
}
