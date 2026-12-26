package com.soldi.client.hud;

import com.soldi.ModSounds;
import com.soldi.client.ClientMatch;
import com.soldi.client.Sounds;
import com.soldi.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Nearly broke: the edges of the screen turn red with every heartbeat. */
public final class ScreenFx {
    private ScreenFx() {
    }

    /** Ticks between two heartbeats with little money, and with almost nothing. */
    private static final int SLOW = 34;
    private static final int FAST = 16;

    private static int beat;
    private static int every = SLOW;
    private static boolean broke;

    public static void tick() {
        Net.MatchState s = ClientMatch.state();
        Net.Entry me = ClientMatch.mine();
        boolean before = broke;
        broke = s != null && me != null && ClientMatch.playing() && !s.paused() && me.balance() <= s.broke();
        if (!broke) {
            beat = 0;
            every = SLOW;
            return;
        }
        int now = me.balance() <= Math.max(1, s.broke() / 3) ? FAST : SLOW;
        if (!before || now == FAST && every == SLOW) {
            // the "uh-oh" only when it gets worse
            Sounds.ui(ModSounds.NEARLY_BROKE, now == FAST ? 1.12F : 1.0F, 0.7F);
        }
        every = now;
        if (++beat >= every) {
            beat = 0;
            Sounds.ui(SoundEvents.WARDEN_HEARTBEAT, every == FAST ? 1.15F : 1.0F, 0.8F);
        }
    }

    public static void draw(GuiGraphicsExtractor g, float partial) {
        if (!broke) {
            return;
        }
        float t = beat + partial;
        float pulse = Mth.clamp(1.0F - t / (every * 0.8F), 0.0F, 1.0F);
        int a = (int) (40 + (every == FAST ? 120 : 80) * pulse * pulse);
        int w = g.guiWidth();
        int h = g.guiHeight();
        int size = 34;
        int edge = ARGB.color(a, 0xC0, 0x10, 0x10);
        int none = ARGB.color(0, 0xC0, 0x10, 0x10);
        g.fillGradient(0, 0, w, size, edge, none);
        g.fillGradient(0, h - size, w, h, none, edge);
        // the sides: strips that fade towards the middle
        int strips = 8;
        for (int i = 0; i < strips; i++) {
            int c = ARGB.color(a * (strips - i) / strips, 0xC0, 0x10, 0x10);
            int x = i * 3;
            g.fill(x, size, x + 3, h - size, c);
            g.fill(w - x - 3, size, w - x, h - size, c);
        }
    }
}
