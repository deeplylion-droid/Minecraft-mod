package com.chiride.client.hud;

import com.chiride.client.ClientMatch;
import com.chiride.client.ChiRideClient;
import com.chiride.client.MicCheck;
import com.chiride.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Over the hotbar: how near I am to laughing (it comes when it is needed); for a ghost, what he can do; and "your microphone is off". */
public final class MeterHud {
    private MeterHud() {
    }

    private static float shown;

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Net.Person me = ClientMatch.me();
        Font font = mc.font;
        float now = mc.level.getGameTime() + partial;
        int mid = g.guiWidth() / 2;
        if (MicCheck.warn()) {
            Component c = Component.translatable(switch (MicCheck.how()) {
                case Net.MIC_PUSH -> "chiride.microfono.premi";
                case Net.MIC_MUTED -> "chiride.microfono.muto";
                default -> "chiride.microfono.niente";
            });
            float s = Text.fit(font, c, g.guiWidth() - 24.0F, 1.0F);
            int w = Math.round(font.width(c) * s);
            int y = g.guiHeight() - 100;
            g.fill(mid - w / 2 - 4, y - 3, mid + w / 2 + 4, y + 11, ((int) now / 10 & 1) == 0 ? 0xD0901010 : 0xD0601010);
            Text.centered(g, font, c, mid, y + (1.0F - s) * 4.0F, s, 0xFFFFFFFF);
        }
        if (ClientMatch.ghost()) {
            int wait = ClientMatch.ghostWait();
            boolean busy = ClientMatch.tempt() != null;
            Component c = wait > 0 ? Component.translatable("chiride.fantasma.aspetta", String.valueOf((wait + 19) / 20))
                    : busy ? Component.translatable("chiride.fantasma.occupato") : Component.translatable("chiride.fantasma.pronto", ChiRideClient.VAR.getTranslatedKeyMessage());
            float s = Text.fit(font, c, g.guiWidth() - 24.0F, 1.0F);
            int w = Math.round(font.width(c) * s);
            int y = g.guiHeight() - 78;
            g.fill(mid - w / 2 - 16, y - 4, mid + w / 2 + 6, y + 12, 0xA0301838);
            Art.draw(g, Art.SAD_CLOWN, mid - w / 2.0F - 15.0F, y - 3.0F, 32, 32, 0.44F, 0xFFFFFFFF);
            Text.centered(g, font, c, mid + 2.0F, y, s, wait > 0 || busy ? 0xFFB8A8C8 : 0xFFFFE080);
            return;
        }
        if (me == null || me.is(Net.OUT) || !(ClientMatch.counts() || ClientMatch.flag(Net.TRIAL))) {
            shown = 0.0F;
            return;
        }
        float m = ClientMatch.meter(me.id(), partial);
        float want = m > 0.22F || ClientMatch.flag(Net.TRIAL) ? 1.0F : 0.0F;
        shown += (want - shown) * (want > shown ? 0.35F : 0.06F);
        if (shown < 0.03F) {
            return;
        }
        float tremble = m > 0.5F ? (m - 0.4F) * 3.2F : 0.0F;
        float x = mid - 84.0F + tremble * Mth.sin(now * 3.1F);
        float y = g.guiHeight() - 84.0F + tremble * 0.6F * Mth.sin(now * 4.3F + 1.0F);
        int a = ARGB.white(shown);
        Art.piece(g, Art.METER, x, y, 0, 0, 168, 16, 256, 64, 1.0F, a);
        int w = Math.round(160.0F * Mth.clamp(m, 0.0F, 1.0F));
        if (w > 0) {
            Art.piece(g, Art.METER, x + 4.0F, y + 4.0F, 0, 16, w, 8, 256, 64, 1.0F, a);
        }
        Art.face(g, m, x - 25.0F, y - 5.0F, 26.0F, a);
        if (m > 0.5F) {
            Component c = Component.translatable(m > 0.8F ? "chiride.risometro.no" : "chiride.risometro.trattieni");
            Text.centered(g, font, c, mid, y - 14.0F, 1.2F + 0.1F * Mth.sin(now * 0.8F), ARGB.color((int) (255 * shown), m > 0.8F ? 0xFF6050 : 0xFFE070));
        }
    }
}
