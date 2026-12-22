package com.troll.client.hud;

import com.troll.client.Casting;
import com.troll.client.ClientState;
import com.troll.client.Targeting;
import com.troll.client.TrollClient;
import com.troll.client.screen.WheelScreen;
import com.troll.config.TrollConfig;
import com.troll.data.King;
import com.troll.data.ModData;
import com.troll.power.Power;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Only on the king's screen: his character's name and the eight powers with their recharge on the left,
 * whom he is aiming at under the crosshair, and how long he stays invisible.
 */
public final class TrollHud {
    private TrollHud() {
    }

    private static final int SLOT = 19;
    private static final int[] READY_AT = new int[Power.ALL.length];
    private static int clock;

    public static void tick() {
        clock++;
        for (Power p : Power.ALL) {
            // a little flash when a power is ready again
            if (ClientState.cooling(p) > 0) {
                READY_AT[p.ordinal()] = clock;
            }
        }
    }

    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientState.amKing()) {
            return;
        }
        Font font = mc.font;
        TrollConfig cfg = ClientState.config;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float t = clock + delta.getGameTimeDeltaPartialTick(false);
        King king = ModData.king(mc.player);
        long now = ClientState.now();

        if (!(mc.gui.screen() instanceof WheelScreen)) {
            target(g, font, mc, w, h, t);
        }

        int n = Power.ALL.length;
        int y0 = h / 2 - (n * SLOT) / 2 + 4;
        // the name, with a broken copy that jumps now and then
        Component name = Component.literal(cfg.name().toUpperCase(Locale.ITALIAN));
        int jump = ((int) (t / 4.0F) % 11) == 0 ? 1 : 0;
        if (jump != 0) {
            g.text(font, name, 5, y0 - 13, ClientState.color2());
        }
        g.text(font, name, 4 - jump, y0 - 13, ClientState.color());
        for (Power p : Power.ALL) {
            slot(g, font, p, cfg, 4, y0 + p.ordinal() * SLOT, t);
        }
        int under = y0 + n * SLOT + 2;
        if (king.invisible(now)) {
            g.text(font, Component.translatable("troll.hud.invisible", (king.invisibleUntil() - now + 19) / 20), 4, under, ClientState.color2());
            under += 10;
        }
        g.pose().pushMatrix();
        g.pose().translate(4.0F, under + 1.0F);
        g.pose().scale(0.7F, 0.7F);
        g.text(font, Component.translatable("troll.hud.key", TrollClient.WHEEL.getTranslatedKeyMessage()), 0, 0, 0xFFA8A0B8);
        g.pose().popMatrix();
    }

    private static void slot(GuiGraphicsExtractor g, Font font, Power p, TrollConfig cfg, int x, int y, float t) {
        TrollConfig.PowerCfg pc = cfg.power(p);
        long cooling = ClientState.cooling(p);
        boolean ready = pc.active() && cooling <= 0;
        g.fill(x, y, x + 17, y + 17, ready ? 0xA0140820 : 0xC0080810);
        g.outline(x, y, 17, 17, ready ? ARGB.color(200, cfg.color()) : 0x80404050);
        g.blit(RenderPipelines.GUI_TEXTURED, ScreenFx.icon(p), x + 1, y + 1, 0, 0, 15, 15, 32, 32, 32, 32,
                !pc.active() ? 0xFF303034 : ready ? 0xFFFFFFFF : 0xFF707078);
        if (cooling > 0 && pc.active()) {
            float k = Mth.clamp(cooling / (float) Math.max(1, pc.cooldown()), 0.0F, 1.0F);
            g.fill(x + 1, y + 16 - (int) (15 * k), x + 16, y + 16, 0xA0000000);
            g.text(font, Component.literal(String.valueOf((cooling + 19) / 20)), x + 20, y + 5, 0xFFFFD060);
        } else if (ready) {
            int since = clock - READY_AT[p.ordinal()];
            if (READY_AT[p.ordinal()] > 0 && since < 12) {
                g.fill(x - 1, y - 1, x + 18, y + 18, ARGB.color((int) (190 * (1.0F - since / 12.0F)), cfg.color2()));
            }
        }
        g.pose().pushMatrix();
        g.pose().translate(x + 12.5F, y + 11.5F);
        g.pose().scale(0.6F, 0.6F);
        g.text(font, Component.literal(String.valueOf(p.ordinal() + 1)), 0, 0, 0xFFE0D8F0);
        g.pose().popMatrix();
    }

    private static void target(GuiGraphicsExtractor g, Font font, Minecraft mc, int w, int h, float t) {
        int cx = w / 2;
        int cy = h / 2;
        Component said = Casting.lastSaid();
        if (said != null) {
            float a = Mth.clamp((30 - Casting.saidAge()) / 8.0F, 0.0F, 1.0F);
            g.centeredText(font, said, cx, cy + 24, ARGB.color((int) (255 * a), 0xFFFFFF));
        }
        AbstractClientPlayer target = Targeting.current(mc);
        if (target == null) {
            return;
        }
        // four corners closing round the crosshair, and the name
        int r = 9 + (((int) t / 6) & 1);
        int c = ClientState.color();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                int x = cx + sx * r - (sx < 0 ? 0 : 1);
                int y = cy + sy * r - (sy < 0 ? 0 : 1);
                g.fill(Math.min(x, x - sx * 3), y, Math.max(x, x - sx * 3) + 1, y + 1, c);
                g.fill(x, Math.min(y, y - sy * 3), x + 1, Math.max(y, y - sy * 3) + 1, c);
            }
        }
        g.centeredText(font, target.getDisplayName(), cx, cy + 13, ClientState.color2());
    }
}
