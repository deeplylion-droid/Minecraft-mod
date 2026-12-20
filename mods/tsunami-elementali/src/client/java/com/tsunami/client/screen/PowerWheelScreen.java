package com.tsunami.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsunami.Tsunami;
import com.tsunami.client.ClientGame;
import com.tsunami.client.TsunamiClient;
import com.tsunami.data.ModData;
import com.tsunami.element.Element;
import com.tsunami.net.Net;
import com.tsunami.power.Power;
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
 * The gauntlet's wheel (key B): the ten powers round a circle, the unlocked ones in colour. Click one (or
 * press its number, 0 for the tenth) to put it in the gauntlet; held B and let go on a power does the same.
 */
public class PowerWheelScreen extends Screen {
    /** Fourteen powers round the ring: room for each square. */
    private static final int RADIUS = 96;
    /** The keys after 1-9 and 0 (the eleventh to the fourteenth power). */
    private static final int[] MORE_KEYS = {InputConstants.KEY_Q, InputConstants.KEY_E, InputConstants.KEY_R, InputConstants.KEY_T};
    private static final String[] MORE_LABELS = {"Q", "E", "R", "T"};
    private final long openedAt = System.currentTimeMillis();
    private boolean letGo;
    private int ticks;
    /** Where the pointer was when the wheel opened: letting go of B picks a power only if the pointer moved to it. */
    private double startX = Double.NaN;
    private double startY = Double.NaN;

    public PowerWheelScreen() {
        super(Component.translatable("screen.tsunami.wheel"));
        this.letGo = !TsunamiClient.WHEEL.isDown();
    }

    private static String label(int i) {
        return i < 10 ? String.valueOf((i + 1) % 10) : i - 10 < MORE_LABELS.length ? MORE_LABELS[i - 10] : "";
    }

    private static float angle(int i) {
        return (float) (i * Math.PI * 2.0 / Power.ALL.length - Math.PI / 2.0);
    }

    private Power at(double mx, double my) {
        double dx = mx - this.width / 2.0;
        double dy = my - this.height / 2.0;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < 30 || d > RADIUS + 34) {
            return null;
        }
        double a = Math.atan2(dy, dx) + Math.PI / 2.0;
        int i = Math.floorMod((int) Math.round(a / (Math.PI * 2.0 / Power.ALL.length)), Power.ALL.length);
        return Power.ALL[i];
    }

    private static boolean unlocked(Power p) {
        return (ClientGame.team.powers() & p.bit()) != 0;
    }

    private void choose(Power p) {
        ClientPlayNetworking.send(new Net.ChoosePower(p.ordinal()));
        this.onClose();
    }

    @Override
    public void tick() {
        this.ticks++;
    }

    @Override
    protected void init() {
        super.init();
        if (Double.isNaN(this.startX) && this.minecraft != null) {
            this.startX = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
            this.startY = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Power p = this.at(event.x(), event.y());
        if (p != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.choose(p);
            return true;
        }
        this.onClose();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) {
            this.choose(Power.ALL[key - InputConstants.KEY_1]);
            return true;
        }
        if (key == InputConstants.KEY_0 && Power.ALL.length > 9) {
            this.choose(Power.ALL[9]);
            return true;
        }
        for (int i = 0; i < MORE_KEYS.length; i++) {
            if (key == MORE_KEYS[i] && Power.ALL.length > 10 + i) {
                this.choose(Power.ALL[10 + i]);
                return true;
            }
        }
        if (TsunamiClient.WHEEL.matches(event)) {
            if (this.letGo) {
                this.onClose();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (TsunamiClient.WHEEL.matches(event) && this.minecraft != null && !this.letGo) {
            this.letGo = true;
            double mx = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
            double my = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
            // a quick tap of B leaves the wheel open (then a click or a key); only a pointer that moved picks on release
            boolean moved = Double.isNaN(this.startX) || Math.abs(mx - this.startX) + Math.abs(my - this.startY) > 6.0;
            Power p = moved ? this.at(mx, my) : null;
            if (p != null) {
                this.choose(p);
            } else if (System.currentTimeMillis() - this.openedAt > 350) {
                this.onClose();
            }
        }
        return super.keyReleased(event);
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
        int cx = this.width / 2;
        int cy = this.height / 2;
        Power hovered = this.at(mouseX, mouseY);
        Integer chosen = this.minecraft != null && this.minecraft.player != null ? this.minecraft.player.getAttached(ModData.POWER) : null;
        float t = this.ticks + a;
        // the ring
        int seg = 80;
        for (int i = 0; i < seg; i++) {
            float ang = (float) (i * Math.PI * 2.0 / seg);
            int x = cx + Math.round(Mth.cos(ang) * (RADIUS + 1));
            int y = cy + Math.round(Mth.sin(ang) * (RADIUS + 1));
            Element e = Element.ALL[(i * Element.ALL.length / seg) % Element.ALL.length];
            float glow = 0.5F + 0.5F * Mth.sin(t * 0.12F - i * 0.3F);
            g.fill(x - 1, y - 1, x + 1, y + 1, ARGB.color((int) (120 + 120 * glow), (e.colour >> 16) & 255, (e.colour >> 8) & 255, e.colour & 255));
        }
        g.centeredText(this.font, this.title, cx, Math.max(3, cy - RADIUS - 42), 0xFFFFFFFF);
        g.pose().pushMatrix();
        g.pose().translate(cx, Math.max(14, cy - RADIUS - 31));
        g.pose().scale(0.75F, 0.75F);
        g.centeredText(this.font, Component.translatable("screen.tsunami.wheel.hint"), 0, 0, 0xFFA0B0C0);
        g.pose().popMatrix();
        for (Power p : Power.ALL) {
            int i = p.ordinal();
            float ang = angle(i);
            int x = cx + Math.round(Mth.cos(ang) * RADIUS);
            int y = cy + Math.round(Mth.sin(ang) * RADIUS);
            boolean open = unlocked(p);
            boolean hover = p == hovered;
            boolean current = chosen != null && chosen == i;
            int half = hover ? 18 : 15;
            int c = p.element.colour;
            g.fill(x - half, y - half, x + half, y + half, hover ? 0xD0203040 : 0xB0081018);
            g.outline(x - half, y - half, half * 2, half * 2, current ? 0xFFFFFFFF : open ? ARGB.color(255, (c >> 16) & 255, (c >> 8) & 255, c & 255) : 0xFF404040);
            int size = hover ? 30 : 24;
            String icon = open ? p.id : "locked";
            g.blit(RenderPipelines.GUI_TEXTURED, Tsunami.id("textures/gui/power/" + icon + ".png"), x - size / 2, y - size / 2, 0, 0, size, size, 32, 32,
                    32, 32, open ? 0xFFFFFFFF : 0xFF909090);
            g.text(this.font, Component.literal(label(i)), x - half + 2, y - half + 2, 0xFFB0B0B0);
        }
        if (hovered != null) {
            boolean open = unlocked(hovered);
            g.centeredText(this.font, hovered.title(), cx, cy - 14, 0xFFFFFFFF);
            int y = cy - 3;
            for (var line : this.font.split(Component.translatable("power.tsunami." + hovered.id + ".desc"), 120)) {
                g.pose().pushMatrix();
                g.pose().translate(cx, y);
                g.pose().scale(0.7F, 0.7F);
                g.centeredText(this.font, line, 0, 0, 0xFFC8D0D8);
                g.pose().popMatrix();
                y += 7;
            }
            if (!open) {
                g.pose().pushMatrix();
                g.pose().translate(cx, y + 2);
                g.pose().scale(0.7F, 0.7F);
                g.centeredText(this.font, Component.translatable("screen.tsunami.wheel.locked", hovered.element.amount(hovered.cost)), 0, 0, 0xFFFF9070);
                g.pose().popMatrix();
            }
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }
}
