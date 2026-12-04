package com.naufraghi.client.anaconda;

import com.naufraghi.Naufraghi;
import com.naufraghi.entity.Anaconda;
import com.naufraghi.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Being swallowed, client side: the screen closes in red while you go down the throat; inside it is
 * dark, wet and moving, and every left click is a blow from inside (see {@link Anaconda#struggle}).
 * The others don't see you any more, only the lump in the snake.
 */
public final class Swallowed {
    private Swallowed() {
    }

    /** On a living entity's render state: the anaconda's yaw while it is being swallowed (drawn lying, going in head first). */
    public static final RenderStateDataKey<Float> LYING = RenderStateDataKey.create(() -> "naufraghi:swallowed");
    /** With {@link #LYING}: the swing of the hammock the body lies in (degrees). */
    public static final RenderStateDataKey<Float> SWING = RenderStateDataKey.create(() -> "naufraghi:swing");
    private static final Identifier STOMACH = Naufraghi.id("textures/gui/stomach.png");
    private static int clicks;

    /** How far in the local player is: -1 not swallowed, 0..1 going down, 1 inside. */
    public static float inside(float partial) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !(p.getVehicle() instanceof Anaconda a)) {
            return -1.0F;
        }
        return progress(a, partial);
    }

    private static float progress(Anaconda a, float partial) {
        if (a.mode() == Anaconda.SWALLOW) {
            return Mth.clamp(a.modeAge(partial) / Anaconda.SWALLOWED_AT, 0.0F, 1.0F);
        }
        return a.mode() == Anaconda.DIGEST ? 1.0F : -1.0F;
    }

    /** Fully inside: not drawn at all. */
    public static boolean hidden(Entity e) {
        return e.getVehicle() instanceof Anaconda a && progress(a, 0.0F) >= 1.0F;
    }

    /** Before vanilla reads the keys: inside, a left click hits the snake from within; nothing else can be used. */
    public static void startTick(Minecraft mc) {
        if (inside(0.0F) < 0.0F) {
            return;
        }
        while (mc.options.keyAttack.consumeClick()) {
            if (ClientPlayNetworking.canSend(Net.Struggle.TYPE)) {
                ClientPlayNetworking.send(new Net.Struggle());
            }
            clicks++;
        }
        while (mc.options.keyUse.consumeClick()) {
            clicks++;
        }
    }

    /** The view: red closing in while swallowed, then the inside of the snake. */
    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float k = inside(partial);
        if (k < 0.0F || mc.level == null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        float t = mc.level.getGameTime() + partial;
        if (k < 1.0F) {
            // the throat closing in from the edges
            int a = (int) (255 * k);
            int edge = (int) (Math.max(w, h) * 0.5F * k);
            for (int i = 0; i < edge; i += 3) {
                int al = (int) (a * (1.0F - (float) i / Math.max(1, edge)));
                int c = ARGB.color(Math.min(255, al + 40), 70, 8, 10);
                g.fill(0, i, w, i + 3, c);
                g.fill(0, h - i - 3, w, h - i, c);
                g.fill(i, 0, i + 3, h, c);
                g.fill(w - i - 3, 0, w - i, h, c);
            }
            g.fill(0, 0, w, h, ARGB.color((int) (180 * k * k), 40, 4, 6));
            return;
        }
        // inside: the wet walls, squeezing in waves
        g.fill(0, 0, w, h, ARGB.color(255, 22, 3, 5));
        float squeeze = 0.5F + 0.5F * Mth.sin(t * 0.18F);
        int pad = (int) (12 + 22 * squeeze);
        float scroll = (t * 0.6F) % 256.0F;
        g.blit(RenderPipelines.GUI_TEXTURED, STOMACH, -pad, -pad, 0.0F, scroll, w + pad * 2, h + pad * 2, 256, 256, 256, 256,
                ARGB.color(255, (int) (200 + 55 * squeeze), 255, 255));
        // darker at the edges
        int edge = (int) (h * 0.3F);
        for (int i = 0; i < edge; i += 2) {
            int al = (int) (170 * (1.0F - (float) i / edge));
            int c = ARGB.color(al, 8, 0, 2);
            g.fill(0, i, w, i + 2, c);
            g.fill(0, h - i - 2, w, h - i, c);
            g.fill(i, 0, i + 2, h, c);
            g.fill(w - i - 2, 0, w - i, h, c);
        }
        Component hint = Component.translatable("naufraghi.anaconda.inside").withStyle(ChatFormatting.GOLD);
        int tw = mc.font.width(hint);
        g.text(mc.font, hint, (w - tw) / 2, h - 70, -1, true);
    }
}
