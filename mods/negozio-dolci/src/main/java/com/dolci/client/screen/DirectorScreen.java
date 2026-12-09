package com.dolci.client.screen;

import com.dolci.DolciMod;
import com.dolci.director.DirectorAction;
import com.dolci.network.Net;
import com.dolci.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * The director's remote: nine big buttons, one per plot twist. A click (or the keys 1-9) starts it and closes the
 * remote. "Rewind" wants a second click, so a take is never ruined by mistake.
 */
public class DirectorScreen extends Screen {
    private static final int COLS = 3;
    private static final int BUTTON_W = 78;
    private static final int BUTTON_H = 58;
    private static final int GAP = 6;
    private static final int PAD = 12;
    private static final int HEADER = 34;
    private static final int FOOTER = 24;
    private static final int[] BUTTON_COLORS = {
        0xFF3D7BD9, 0xFF3FA66B, 0xFF7DB33A, 0xFF5E6C7D, 0xFF9C3D3D, 0xFFD0A12A, 0xFFC2185B, 0xFF6D5BA8, 0xFF7A4E2A,
    };

    private final Net.OpenDirector state;
    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private long confirmUntil;
    private int opened;

    public DirectorScreen(Net.OpenDirector state) {
        super(Component.translatable("dolci.director.title"));
        this.state = state;
    }

    @Override
    protected void init() {
        panelW = PAD * 2 + COLS * BUTTON_W + (COLS - 1) * GAP;
        int rows = (DirectorAction.values().length + COLS - 1) / COLS;
        panelH = HEADER + rows * BUTTON_H + (rows - 1) * GAP + FOOTER + PAD;
        left = (width - panelW) / 2;
        top = Math.max(4, (height - panelH) / 2);
    }

    @Override
    public void tick() {
        opened++;
    }

    private int buttonX(int i) {
        return left + PAD + (i % COLS) * (BUTTON_W + GAP);
    }

    private int buttonY(int i) {
        return top + HEADER + (i / COLS) * (BUTTON_H + GAP);
    }

    private boolean enabled(DirectorAction a) {
        return state.shop() || !a.needsShop();
    }

    private int hovered(double mx, double my) {
        DirectorAction[] all = DirectorAction.values();
        for (int i = 0; i < all.length; i++) {
            int x = buttonX(i);
            int y = buttonY(i);
            if (mx >= x && mx < x + BUTTON_W && my >= y && my < y + BUTTON_H) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        float pop = Mth.clamp((opened + partial) / 4.0F, 0.0F, 1.0F);
        float scale = 0.85F + 0.15F * (1.0F - (1.0F - pop) * (1.0F - pop));
        g.pose().pushPose();
        g.pose().translate(width / 2.0F, height / 2.0F, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.pose().translate(-width / 2.0F, -height / 2.0F, 0.0F);
        // the remote's body
        g.fill(left - 3, top - 3, left + panelW + 3, top + panelH + 3, 0xFF15151B);
        g.fill(left, top, left + panelW, top + panelH, 0xFF2B2B36);
        g.fill(left, top, left + panelW, top + HEADER - 6, 0xFF1D1D26);
        // a red "on air" light and the title
        boolean blink = (opened / 10) % 2 == 0;
        g.fill(left + 10, top + 9, left + 18, top + 17, blink ? 0xFFFF3B3B : 0xFF7A1F1F);
        g.drawString(font, title, left + 24, top + 9, 0xFFFFFFFF, true);
        g.drawString(font, status(), left + 24, top + 19, 0xFFB8B8C8, false);
        DirectorAction[] all = DirectorAction.values();
        int hover = hovered(mouseX, mouseY);
        for (int i = 0; i < all.length; i++) {
            drawButton(g, i, all[i], i == hover);
        }
        Component hint = Component.translatable("dolci.director.hint");
        g.drawCenteredString(font, hint, left + panelW / 2, top + panelH - FOOTER + 2, 0xFF8E8EA0);
        g.pose().popPose();
        if (hover >= 0) {
            DirectorAction a = all[hover];
            List<FormattedCharSequence> lines = new ArrayList<>();
            lines.add(Component.translatable(a.key()).withStyle(ChatFormatting.BOLD).getVisualOrderText());
            lines.addAll(font.split(Component.translatable(a.key() + ".desc"), 190));
            if (!enabled(a)) {
                lines.addAll(font.split(Component.translatable("dolci.director.no_shop").withStyle(ChatFormatting.RED), 190));
            }
            g.renderTooltip(font, lines, mouseX, mouseY);
        }
    }

    private Component status() {
        if (!state.shop()) {
            return Component.translatable("dolci.director.status.no_shop").withStyle(ChatFormatting.GOLD);
        }
        return Component.translatable("dolci.director.status", state.customers(), state.seals(),
                Component.translatable(state.rival() ? "dolci.director.yes" : "dolci.director.no"),
                Component.translatable(state.thief() ? "dolci.director.yes" : "dolci.director.no"));
    }

    private void drawButton(GuiGraphics g, int i, DirectorAction a, boolean hover) {
        int x = buttonX(i);
        int y = buttonY(i);
        boolean on = enabled(a);
        boolean confirm = a == DirectorAction.RESET && System.currentTimeMillis() < confirmUntil;
        int base = confirm ? 0xFFE53935 : on ? BUTTON_COLORS[i % BUTTON_COLORS.length] : 0xFF4A4A52;
        int top = lighten(base, hover && on ? 0.35F : 0.15F);
        int bottom = darken(base, 0.35F);
        int press = hover && on ? 1 : 0;
        g.fill(x, y + 2, x + BUTTON_W, y + BUTTON_H + 2, 0xFF101014);
        g.fillGradient(x, y + press, x + BUTTON_W, y + BUTTON_H + press, top, bottom);
        g.renderOutline(x, y + press, BUTTON_W, BUTTON_H, hover && on ? 0xFFFFFFFF : darken(base, 0.55F));
        ResourceLocation icon = DolciMod.id("textures/gui/director/" + a.icon + ".png");
        if (!on) {
            g.setColor(0.45F, 0.45F, 0.45F, 1.0F);
        }
        g.blit(icon, x + (BUTTON_W - 32) / 2, y + 5 + press, 0, 0, 32, 32, 32, 32);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        Component label = confirm ? Component.translatable("dolci.director.reset.sure") : Component.translatable(a.key());
        List<FormattedCharSequence> lines = font.split(label, BUTTON_W - 6);
        int ly = y + 40 + press - (lines.size() > 1 ? 4 : 0);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x + (BUTTON_W - font.width(line)) / 2, ly, on ? 0xFFFFFFFF : 0xFF9A9AA4, true);
            ly += 9;
        }
        // the number of the key
        g.drawString(font, String.valueOf(i + 1), x + 4, y + 3 + press, 0xCCFFFFFF, true);
    }

    private static int lighten(int c, float f) {
        int r = c >> 16 & 255;
        int gr = c >> 8 & 255;
        int b = c & 255;
        r += (int) ((255 - r) * f);
        gr += (int) ((255 - gr) * f);
        b += (int) ((255 - b) * f);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    private static int darken(int c, float f) {
        int r = (int) ((c >> 16 & 255) * (1 - f));
        int gr = (int) ((c >> 8 & 255) * (1 - f));
        int b = (int) ((c & 255) * (1 - f));
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int i = hovered(mx, my);
            if (i >= 0) {
                press(DirectorAction.values()[i]);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            DirectorAction a = DirectorAction.byOrdinal(key - GLFW.GLFW_KEY_1);
            if (a != null) {
                press(a);
                return true;
            }
        }
        if (key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_9) {
            DirectorAction a = DirectorAction.byOrdinal(key - GLFW.GLFW_KEY_KP_1);
            if (a != null) {
                press(a);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    private void press(DirectorAction a) {
        if (minecraft == null) {
            return;
        }
        if (!enabled(a)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.VILLAGER_NO, 1.0F, 0.6F));
            return;
        }
        if (a == DirectorAction.RESET && System.currentTimeMillis() >= confirmUntil) {
            confirmUntil = System.currentTimeMillis() + 3000;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.REMOTE_CLICK.get(), 0.8F, 0.8F));
            return;
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.REMOTE_CLICK.get(), 1.0F, 0.9F));
        Net.CHANNEL.sendToServer(new Net.Action(a.ordinal()));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
