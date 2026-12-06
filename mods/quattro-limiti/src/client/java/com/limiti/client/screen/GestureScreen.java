package com.limiti.client.screen;

import com.limiti.Limiti;
import com.limiti.client.LimitiClient;
import com.limiti.client.Me;
import com.limiti.gesture.Gesture;
import com.limiti.limit.Limit;
import com.limiti.net.Net;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The gesture wheel (Z): pick a sign, everyone nearby sees it as an animation and a big icon over
 * your head. Keys 1-8 work too. With tied hands the gestures that need hands are greyed out.
 */
public class GestureScreen extends Screen {
    private static final int RADIUS = 64;

    public GestureScreen() {
        super(Component.translatable("limiti.gestures.title"));
    }

    private int cx() {
        return this.width / 2;
    }

    private int cy() {
        return this.height / 2;
    }

    private static float angle(int index) {
        return (float) (index * Math.PI * 2.0 / Gesture.values().length - Math.PI / 2.0);
    }

    private static boolean allowed(Gesture g) {
        return !g.hands || !Me.has(Limit.TIED);
    }

    private Gesture at(double mx, double my) {
        double dx = mx - this.cx();
        double dy = my - this.cy();
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist < 18 || dist > RADIUS + 34) {
            return null;
        }
        double a = Math.atan2(dy, dx) + Math.PI / 2.0;
        int n = Gesture.values().length;
        int index = Math.floorMod((int) Math.round(a / (Math.PI * 2.0 / n)), n);
        return Gesture.byOrdinal(index);
    }

    private void make(Gesture gesture) {
        if (gesture == null || !allowed(gesture)) {
            return;
        }
        ClientPlayNetworking.send(new Net.MakeGesture(gesture.ordinal()));
        this.onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Gesture g = this.at(event.x(), event.y());
        if (g != null) {
            this.make(g);
            return true;
        }
        this.onClose();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key >= InputConstants.KEY_1 && key < InputConstants.KEY_1 + Gesture.values().length) {
            this.make(Gesture.byOrdinal(key - InputConstants.KEY_1));
            return true;
        }
        if (LimitiClient.GESTURES.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Gesture hovered = this.at(mouseX, mouseY);
        int cx = this.cx();
        int cy = this.cy();
        g.centeredText(this.font, this.title, cx, cy - RADIUS - 42, 0xFFFFFFFF);
        Gesture[] all = Gesture.values();
        for (int i = 0; i < all.length; i++) {
            Gesture gesture = all[i];
            boolean ok = allowed(gesture);
            float ang = angle(i);
            int x = cx + Math.round(Mth.cos(ang) * RADIUS);
            int y = cy + Math.round(Mth.sin(ang) * RADIUS);
            boolean hover = gesture == hovered && ok;
            int half = hover ? 21 : 18;
            g.fill(x - half, y - half, x + half, y + half, hover ? 0xD0405060 : 0xA0101418);
            g.outline(x - half, y - half, half * 2, half * 2, hover ? 0xFFFFFFFF : 0xFF5A6070);
            int size = hover ? 32 : 26;
            g.blit(RenderPipelines.GUI_TEXTURED, Limiti.id("textures/gui/gestures/" + gesture.id() + ".png"), x - size / 2, y - size / 2 - 3,
                    0, 0, size, size, 32, 32, 32, 32, ARGB.white(ok ? 1.0F : 0.25F));
            g.text(this.font, Component.literal(String.valueOf(i + 1)), x - half + 2, y - half + 2, ok ? 0xFFB0B0B0 : 0xFF505050);
            g.pose().pushMatrix();
            g.pose().translate(x, y + half - 8);
            g.pose().scale(0.75F, 0.75F);
            g.centeredText(this.font, gesture.displayName(), 0, 0, !ok ? 0xFF606060 : hover ? 0xFFFFFF80 : 0xFFE0E0E0);
            g.pose().popMatrix();
        }
        if (hovered != null) {
            g.centeredText(this.font, allowed(hovered) ? hovered.displayName() : Component.translatable("limiti.gestures.no_hands"),
                    cx, cy - 4, allowed(hovered) ? 0xFFFFFF80 : 0xFFFF7070);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }
}
