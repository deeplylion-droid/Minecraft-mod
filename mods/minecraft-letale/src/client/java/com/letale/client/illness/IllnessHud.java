package com.letale.client.illness;

import com.letale.Letale;
import com.letale.data.Leper;
import com.letale.data.ModData;
import com.letale.effect.ModEffects;
import com.letale.leprosy.LeperPart;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The illnesses on your own screen: the blink of a sneeze, the dark left half when the leper's eye is
 * gone, the urge (red that pulses at the edges, and the bar "YOU HAVE TO GO!" running out), the green
 * of the stink and the haze of the chickenpox fever.
 */
public final class IllnessHud {
    private IllnessHud() {
    }

    private static final Identifier DANGER = Letale.id("textures/gui/danger.png");
    private static final Identifier EYE = Letale.id("textures/gui/one_eye.png");
    private static float blink;
    /** The eye has just popped off: the left half goes dark slowly. */
    private static float eyeFade = 1.0F;

    public static void blink() {
        blink = 1.0F;
    }

    public static void lostEye() {
        eyeFade = 0.0F;
    }

    public static void tick() {
        blink = Math.max(0.0F, blink - 0.22F);
        eyeFade = Math.min(1.0F, eyeFade + 0.05F);
    }

    private static void full(GuiGraphicsExtractor g, Identifier tex, int size, float alpha, int r, int gr, int b) {
        if (alpha <= 0.01F) {
            return;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0.0F, 0.0F, g.guiWidth(), g.guiHeight(), size, size, size, size,
                ARGB.color((int) (255 * Mth.clamp(alpha, 0.0F, 1.0F)), r, gr, b));
    }

    /** Under the HUD, kept with F1. */
    public static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        float time = p.tickCount + partial;
        if (p.hasEffect(ModEffects.STINK)) {
            g.fill(0, 0, w, h, ARGB.color(26, 120, 140, 30));
        }
        if (p.hasEffect(ModEffects.POX)) {
            full(g, DANGER, 256, 0.18F + 0.06F * Mth.sin(time * 0.1F), 255, 90, 90);
        }
        if (p.hasEffect(ModEffects.CRAMP)) {
            full(g, DANGER, 256, 0.45F + 0.15F * Mth.sin(time * 0.6F), 255, 30, 30);
        }
        float urge = IllnessClient.urge(mc, partial);
        if (urge >= 0.0F) {
            float k = 1.0F - urge / IllnessClient.urgeTotal();
            float pulse = 0.5F + 0.5F * Mth.sin(time * (0.4F + 0.8F * k));
            full(g, DANGER, 256, 0.15F + 0.45F * k * pulse, 150, 90, 30);
        }
        Leper leper = ModData.leper(p);
        if (leper != null && leper.lost(LeperPart.EYE.bit()) && mc.options.getCameraType().isFirstPerson()) {
            // one eye: the left of the sight is dark
            g.blit(RenderPipelines.GUI_TEXTURED, EYE, 0, 0, 0.0F, 0.0F, w, h, 256, 256, 256, 256,
                    ARGB.color((int) (255 * Mth.clamp(eyeFade, 0.0F, 1.0F)), 255, 255, 255));
        }
        if (blink > 0.01F) {
            g.fill(0, 0, w, h, ARGB.color((int) (235 * Math.min(1.0F, blink)), 0, 0, 0));
        }
    }

    /** On the HUD (hidden with F1): the urge's bar above the hotbar. */
    public static void hud(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) {
            return;
        }
        float urge = IllnessClient.urge(mc, partial);
        if (urge < 0.0F) {
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float time = p.tickCount + partial;
        float k = urge / IllnessClient.urgeTotal();
        Component c = Component.translatable("letale.hud.urge").withStyle(ChatFormatting.BOLD);
        float shake = (1.0F - k) * 2.5F;
        int x = (int) (w / 2.0F + Mth.sin(time * 2.7F) * shake);
        int y = h - 84;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1.5F, 1.5F);
        g.text(font, c, -font.width(c) / 2, 0, ARGB.color(255, 235, 170, 60), true);
        g.pose().popMatrix();
        int bw = 120;
        int bx = w / 2 - bw / 2;
        int by = y + 16;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 5, 0xC0000000);
        int fill = (int) (bw * Mth.clamp(k, 0.0F, 1.0F));
        int color = k > 0.5F ? 0xFFE0A030 : k > 0.25F ? 0xFFE06A20 : (time % 6 < 3 ? 0xFFFF3020 : 0xFFB01810);
        g.fill(bx, by, bx + fill, by + 4, color);
    }
}
