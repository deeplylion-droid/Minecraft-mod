package com.prigioni.client.cctv;

import com.mojang.blaze3d.platform.InputConstants;
import com.prigioni.ModSounds;
import com.prigioni.Prigioni;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * The monitor while watching a security camera: the world as the camera sees it (the camera mixin moves the view),
 * a grey grain, scan lines, the red REC light, the camera's number and the time; a burst of static at each switch.
 * Arrows, A/D or a click change camera; Esc closes.
 */
public class CameraScreen extends Screen {
    public static final Identifier OVERLAY = Prigioni.id("textures/gui/camera_overlay.png");
    private static final RandomSource RANDOM = RandomSource.create();
    private boolean overlay;
    private int ticks;

    public CameraScreen() {
        super(Component.translatable("prigioni.cameras.title"));
    }

    @Override
    protected void init() {
        this.overlay = this.minecraft.getResourceManager().getResource(OVERLAY).isPresent();
    }

    @Override
    public void tick() {
        this.ticks++;
    }

    private void switchCamera(int d) {
        CameraView.next(d);
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PHONE_TAP, 0.7F, 0.6F));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_D || k == InputConstants.KEY_SPACE) {
            this.switchCamera(1);
            return true;
        }
        if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_A) {
            this.switchCamera(-1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        this.switchCamera(event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? -1 : 1);
        return true;
    }

    @Override
    public void removed() {
        CameraView.close();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        // no blur and no dim: the world is the picture
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int w = this.width;
        int h = this.height;
        // a grey wash and scan lines
        g.fill(0, 0, w, h, 0x28303830);
        for (int y = 0; y < h; y += 2) {
            g.fill(0, y, w, y + 1, 0x16000000);
        }
        // grain
        for (int i = 0; i < 120; i++) {
            int x = RANDOM.nextInt(w);
            int y = RANDOM.nextInt(h);
            g.fill(x, y, x + 1, y + 1, RANDOM.nextBoolean() ? 0x30FFFFFF : 0x30000000);
        }
        if (this.overlay) {
            g.blit(RenderPipelines.GUI_TEXTURED, OVERLAY, 0, 0, 0.0F, 0.0F, w, h, w, h);
        } else {
            // dark corners
            int band = Math.max(10, h / 6);
            for (int i = 0; i < 8; i++) {
                int a8 = 18 * (8 - i);
                int o = band * i / 8;
                g.fill(0, o, w, o + band / 8 + 1, a8 << 24);
                g.fill(0, h - o - band / 8 - 1, w, h - o, a8 << 24);
                g.fill(o, 0, o + band / 8 + 1, h, a8 << 24);
                g.fill(w - o - band / 8 - 1, 0, w - o, h, a8 << 24);
            }
            // the corners of the frame
            int c = 0xC0FFFFFF;
            int m = 14;
            int l = 18;
            g.fill(m, m, m + l, m + 2, c);
            g.fill(m, m, m + 2, m + l, c);
            g.fill(w - m - l, m, w - m, m + 2, c);
            g.fill(w - m - 2, m, w - m, m + l, c);
            g.fill(m, h - m - 2, m + l, h - m, c);
            g.fill(m, h - m - l, m + 2, h - m, c);
            g.fill(w - m - l, h - m - 2, w - m, h - m, c);
            g.fill(w - m - 2, h - m - l, w - m, h - m, c);
        }
        // REC and the camera's number; the overlay has its own REC pill and clear places for the texts
        Component cam = Component.translatable("prigioni.cameras.cam", CameraView.index() + 1, CameraView.count());
        long time = this.minecraft.level == null ? 0L : (this.minecraft.level.getOverworldClockTime() + 6000L) % 24000L;
        long seconds = this.minecraft.level == null ? 0L : this.minecraft.level.getGameTime() / 20L % 60L;
        String clock = String.format("%02d:%02d:%02d", time / 1000, (time % 1000) * 60 / 1000, seconds);
        Component help = Component.translatable("prigioni.cameras.help");
        if (this.overlay) {
            float sx = w / 256.0F;
            float sy = h / 144.0F;
            if ((this.ticks / 12) % 2 == 1) {
                // the red light of the pill goes dark every other half second
                int cx = Math.round(21.5F * sx);
                int cy = Math.round(19.5F * sy);
                int r = Math.round(4.0F * Math.min(sx, sy));
                g.fill(cx - r, cy - r, cx + r, cy + r, 0xC0300808);
            }
            int top = Math.round(19.0F * sy) - 4;
            int bottom = Math.round(124.5F * sy) - 4;
            g.text(this.font, cam, Math.round(243.0F * sx) - 4 - this.font.width(cam), top, 0xFFFFFFFF, true);
            g.text(this.font, Component.literal(clock), Math.round(243.0F * sx) - 4 - this.font.width(clock), bottom, 0xFFFFFFFF, true);
            g.centeredText(this.font, help, w / 2, bottom, 0xC0FFFFFF);
        } else {
            if ((this.ticks / 12) % 2 == 0) {
                g.fill(22, 22, 28, 28, 0xFFFF2020);
            }
            g.text(this.font, Component.literal("REC"), 32, 21, 0xFFFFFFFF, true);
            g.text(this.font, cam, w - 22 - this.font.width(cam), 21, 0xFFFFFFFF, true);
            g.text(this.font, Component.literal(clock), w - 22 - this.font.width(clock), h - 30, 0xFFFFFFFF, true);
            g.centeredText(this.font, help, w / 2, h - 30, 0xC0FFFFFF);
        }
        // the static of a switch
        int since = CameraView.sinceSwitch();
        if (since < 6) {
            float k = 1.0F - since / 6.0F;
            g.fill(0, 0, w, h, ((int) (200 * k) << 24) | 0x808080);
            for (int i = 0; i < 600 * k; i++) {
                int x = RANDOM.nextInt(w);
                int y = RANDOM.nextInt(h);
                int s = 1 + RANDOM.nextInt(3);
                g.fill(x, y, x + s, y + 1, RANDOM.nextBoolean() ? 0xFFFFFFFF : 0xFF000000);
            }
            int bar = Mth.floor(h * RANDOM.nextFloat());
            g.fill(0, bar, w, bar + 6, 0x80FFFFFF);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }
}
