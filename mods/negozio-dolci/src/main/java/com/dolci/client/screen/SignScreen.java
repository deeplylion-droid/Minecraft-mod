package com.dolci.client.screen;

import com.dolci.client.render.ShopSignRenderer;
import com.dolci.client.render.SignStyles;
import com.dolci.deco.ShopSignBlockEntity;
import com.dolci.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Writes the shop's name on the sign and chooses its colours and the light bulbs, with a preview. */
public class SignScreen extends Screen {
    private final ShopSignBlockEntity sign;
    private EditBox name;
    private Button styleButton;
    private Button bulbsButton;
    private int style;
    private boolean bulbs;
    private int ticks;

    public SignScreen(ShopSignBlockEntity sign) {
        super(Component.translatable("dolci.sign.title"));
        this.sign = sign;
        this.style = sign.style();
        this.bulbs = sign.bulbs();
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = height / 2 - 10;
        String old = name != null ? name.getValue() : sign.text();
        name = new EditBox(font, cx - 100, y, 200, 20, Component.translatable("dolci.sign.name"));
        name.setMaxLength(ShopSignBlockEntity.MAX_LENGTH);
        name.setValue(old);
        addRenderableWidget(name);
        styleButton = addRenderableWidget(Button.builder(styleLabel(), b -> {
            style = (style + 1) % ShopSignBlockEntity.STYLES;
            b.setMessage(styleLabel());
        }).bounds(cx - 100, y + 26, 98, 20).build());
        bulbsButton = addRenderableWidget(Button.builder(bulbsLabel(), b -> {
            bulbs = !bulbs;
            b.setMessage(bulbsLabel());
        }).bounds(cx + 2, y + 26, 98, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("dolci.sign.done"), b -> done()).bounds(cx - 100, y + 52, 200, 20).build());
        setInitialFocus(name);
    }

    private Component styleLabel() {
        return Component.translatable("dolci.sign.style", Component.translatable("dolci.sign.style." + style));
    }

    private Component bulbsLabel() {
        return Component.translatable(bulbs ? "dolci.sign.bulbs.on" : "dolci.sign.bulbs.off");
    }

    @Override
    public void tick() {
        ticks++;
        name.tick();
    }

    private void done() {
        Net.CHANNEL.sendToServer(new Net.SignEdit(sign.getBlockPos(), name.getValue(), style, bulbs));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            done();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 92, 0xFFFFFFFF);
        preview(g, width / 2, height / 2 - 52);
        super.render(g, mouseX, mouseY, partial);
    }

    /** A small drawing of the sign as it will look. */
    private void preview(GuiGraphics g, int cx, int cy) {
        String text = name.getValue();
        float blocks = ShopSignRenderer.width(font, text);
        int w = Math.round(blocks * 48);
        int h = 36;
        int x0 = cx - w / 2;
        int y0 = cy - h / 2;
        int kind = SignStyles.of(SignStyles.FRAME_KIND, style);
        int frame = kind == SignStyles.CANDY ? 0xFFE53950 : kind == SignStyles.NEON ? 0xFFFF7AD0 : 0xFF8A5A33;
        g.fill(x0, y0, x0 + w, y0 + h, frame);
        if (kind == SignStyles.CANDY) {
            for (int s = 0; s < w; s += 8) {
                g.fill(x0 + s, y0, Math.min(x0 + w, x0 + s + 4), y0 + h, 0xFFFFFFFF);
            }
        }
        g.fill(x0 + 4, y0 + 4, x0 + w - 4, y0 + h - 4, SignStyles.of(SignStyles.PAINT, style));
        if (bulbs) {
            int n = Math.max(3, w / 12);
            for (int k = 0; k <= n; k++) {
                int bx = x0 + 2 + (w - 4) * k / n;
                boolean lit = (k + ticks / 4) % 3 != 0;
                int c = lit ? 0xFFFFF0B0 : 0xFF8A7B5E;
                g.fill(bx - 1, y0 + 1, bx + 2, y0 + 4, c);
                g.fill(bx - 1, y0 + h - 4, bx + 2, y0 + h - 1, c);
            }
        }
        if (!text.isEmpty()) {
            Component label = ShopSignRenderer.label(text);
            int tw = font.width(label);
            float s = Math.min(2.0F, (w - 14) / (float) Math.max(1, tw));
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().scale(s, s, 1);
            if (kind != SignStyles.NEON) {
                g.drawString(font, label, -tw / 2 + 1, -3, SignStyles.of(SignStyles.SHADOW, style), false);
            }
            g.drawString(font, label, -tw / 2, -4, SignStyles.of(SignStyles.TEXT, style), false);
            g.pose().popPose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
