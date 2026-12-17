package com.prigioni.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.prigioni.Prigioni;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.net.Net;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * The choice at the first join: four cards (director of the poor prison, of the rich one, prisoner of the poor one,
 * of the rich one). Click one (or press 1-4), then confirm. It cannot be closed: the server sends it again until
 * the choice is made.
 */
public class ChooserScreen extends Screen {
    public static final String[] CARDS = {"poor_director", "rich_director", "poor_prisoner", "rich_prisoner"};
    private List<List<String>> taken;
    private int selected = -1;
    private boolean waiting;
    private Button confirm;
    private int ticks;
    private int cardW;
    private int cardH;
    private int cardY;
    private final boolean[] art = new boolean[4];

    public ChooserScreen(Net.OpenChooser p) {
        super(Component.translatable("prigioni.chooser.title"));
        this.taken = lists(p);
    }

    private static List<List<String>> lists(Net.OpenChooser p) {
        return List.of(p.poorDirectors(), p.richDirectors(), p.poorPrisoners(), p.richPrisoners());
    }

    public void update(Net.OpenChooser p) {
        this.taken = lists(p);
        this.waiting = false;
        this.updateButton();
    }

    private static Identifier art(int card) {
        return Prigioni.id("textures/gui/card_" + CARDS[card] + ".png");
    }

    @Override
    protected void init() {
        for (int i = 0; i < 4; i++) {
            this.art[i] = this.minecraft.getResourceManager().getResource(art(i)).isPresent();
        }
        this.cardW = Mth.clamp((this.width - 40) / 4, 80, 140);
        this.cardY = 40;
        boolean pictures = this.art[0] && this.art[1] && this.art[2] && this.art[3];
        if (pictures) {
            // the pictures keep their shape (128 x 160); under each one who took it, under the cards what the hovered one means
            this.cardW = Math.min(this.cardW, (int) ((this.height - this.cardY - 92) / 1.25F));
            this.cardH = Math.round(this.cardW * 1.25F) + STRIP;
        } else {
            this.cardH = Mth.clamp(Math.min(this.height - this.cardY - 40, (int) (this.cardW * 1.6F)), 110, 230);
        }
        this.confirm = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.confirm())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
        this.updateButton();
    }

    private void updateButton() {
        if (this.confirm == null) {
            return;
        }
        this.confirm.active = this.selected >= 0 && !this.waiting;
        this.confirm.setMessage(this.waiting ? Component.translatable("prigioni.chooser.waiting")
                : this.selected < 0 ? Component.translatable("prigioni.chooser.pick")
                : Component.translatable("prigioni.chooser.confirm", Component.translatable("prigioni.chooser." + CARDS[this.selected])));
    }

    private int cardX(int i) {
        int gap = 8;
        int total = this.cardW * 4 + gap * 3;
        return (this.width - total) / 2 + i * (this.cardW + gap);
    }

    private int cardAt(double mx, double my) {
        if (my < this.cardY - 4 || my >= this.cardY + this.cardH) {
            return -1;
        }
        for (int i = 0; i < 4; i++) {
            int x = this.cardX(i);
            if (mx >= x && mx < x + this.cardW) {
                return i;
            }
        }
        return -1;
    }

    private void select(int i) {
        if (this.waiting || i < 0 || i > 3) {
            return;
        }
        this.selected = i;
        this.updateButton();
    }

    private void confirm() {
        if (this.selected < 0 || this.waiting) {
            return;
        }
        this.waiting = true;
        this.updateButton();
        ClientPlayNetworking.send(new Net.Choose(this.selected));
    }

    @Override
    public void tick() {
        this.ticks++;
        if (this.minecraft.player != null && ModData.role(this.minecraft.player).settled()) {
            this.minecraft.gui.setScreen(null);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int i = this.cardAt(event.x(), event.y());
        if (i >= 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.select(i);
            if (doubleClick) {
                this.confirm();
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            return true;
        }
        int k = event.key();
        if (k >= InputConstants.KEY_1 && k <= InputConstants.KEY_4) {
            this.select(k - InputConstants.KEY_1);
            return true;
        }
        if (event.isConfirmation() && this.confirm != null && this.confirm.active) {
            this.confirm();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, 0xC0000000);
        g.pose().pushMatrix();
        g.pose().translate(this.width / 2.0F, 9.0F);
        g.pose().scale(1.6F, 1.6F);
        g.centeredText(this.font, this.title, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        g.centeredText(this.font, Component.translatable("prigioni.chooser.subtitle"), this.width / 2, 25, 0xFFB0B0B0);
        int hovered = this.cardAt(mouseX, mouseY);
        for (int i = 0; i < 4; i++) {
            this.card(g, i, i == hovered, a);
        }
        if (this.pictures()) {
            this.meaning(g, hovered >= 0 ? hovered : this.selected);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    /** The height of the strip under a picture that says who took that role. */
    private static final int STRIP = 13;

    private boolean pictures() {
        return this.art[0] && this.art[1] && this.art[2] && this.art[3];
    }

    /** A picture card: the art (with its empty plaque, where the role's name goes), and who took it under it. */
    private void pictureCard(GuiGraphicsExtractor g, int i, boolean hover, float partial) {
        boolean sel = i == this.selected;
        Side side = i % 2 == 0 ? Side.POOR : Side.RICH;
        int x = this.cardX(i);
        int y = this.cardY - (hover || sel ? 4 : 0);
        int w = this.cardW;
        int ph = this.cardH - STRIP;
        float sc = w / 128.0F;
        float time = this.ticks + partial;
        int edge = sel ? 0xFFFFFFFF : side == Side.RICH ? 0xFF8A6A10 : 0xFF4A3420;
        g.fill(x - 2, y - 2, x + w + 2, y + this.cardH + 2, edge);
        g.blit(RenderPipelines.GUI_TEXTURED, art(i), x, y, 0.0F, 0.0F, w, ph, 128, 160, 128, 160);
        if (side == Side.RICH) {
            int shine = (int) ((time * 3.0F + i * 37) % (w + 80)) - 40;
            for (int k = 0; k < 18; k++) {
                int sx = x + shine + k;
                g.fill(Mth.clamp(sx, x, x + w), y, Mth.clamp(sx + 1, x, x + w), y + ph, ARGB.color(30 - Math.abs(k - 9) * 3, 255, 255, 255));
            }
        }
        if (hover && !sel) {
            g.fill(x, y, x + w, y + ph, 0x20FFFFFF);
        }
        // the role's name on the plaque (12,139)-(115,151) of the picture: dark on wood, gold on the rich ones
        Component name = Component.translatable("prigioni.chooser." + CARDS[i]).withStyle(s -> s.withBold(true));
        float px = x + 63.5F * sc;
        float py = y + 145.0F * sc;
        float fit = Math.min(1.0F, Math.min(101.0F * sc / Math.max(1, this.font.width(name)), 11.0F * sc / 8.0F));
        g.pose().pushMatrix();
        g.pose().translate(px, py - 4.0F * fit);
        g.pose().scale(fit, fit);
        int ink = side == Side.RICH ? 0xFFFFE08A : 0xFF3A2410;
        g.text(this.font, name, -this.font.width(name) / 2, 0, ink, false);
        g.pose().popMatrix();
        // who took it already
        List<String> who = this.taken.get(i);
        Component t = who.isEmpty() ? Component.translatable("prigioni.chooser.nobody") : Component.literal(String.join(", ", who));
        g.fill(x, y + ph, x + w, y + this.cardH, 0xD0000000);
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, y + ph + 3);
        float ts = Math.min(0.85F, (w - 6.0F) / Math.max(1, this.font.width(t)));
        g.pose().scale(ts, ts);
        g.centeredText(this.font, t, 0, 0, who.isEmpty() ? 0xFF909090 : 0xFFFFFFFF);
        g.pose().popMatrix();
        g.text(this.font, Component.literal(String.valueOf(i + 1)), x + 4, y + 4, 0xC0FFFFFF);
    }

    /** What the hovered (or chosen) role means, in a panel under the cards. */
    private void meaning(GuiGraphicsExtractor g, int i) {
        int top = this.cardY + this.cardH + 8;
        int bottom = this.height - 34;
        int w = Math.min(this.width - 40, 4 * this.cardW + 24);
        int x = (this.width - w) / 2;
        if (bottom - top < 20) {
            return;
        }
        g.fill(x, top, x + w, bottom, 0xA0000000);
        if (i < 0) {
            g.centeredText(this.font, Component.translatable("prigioni.chooser.pick"), this.width / 2, top + (bottom - top) / 2 - 4, 0xFF909090);
            return;
        }
        Side side = i % 2 == 0 ? Side.POOR : Side.RICH;
        int ty = top + 5;
        g.centeredText(this.font, Component.translatable("prigioni.chooser." + CARDS[i]).withStyle(s -> s.withBold(true)), this.width / 2, ty,
                0xFF000000 | side.colour);
        ty += 12;
        for (FormattedCharSequence line : this.font.split(Component.translatable("prigioni.chooser." + CARDS[i] + ".text"), w - 16)) {
            if (ty + 9 > bottom) {
                break;
            }
            g.centeredText(this.font, line, this.width / 2, ty, 0xFFE8E8E8);
            ty += 10;
        }
    }

    private void card(GuiGraphicsExtractor g, int i, boolean hover, float partial) {
        if (this.pictures()) {
            this.pictureCard(g, i, hover, partial);
            return;
        }
        boolean sel = i == this.selected;
        Side side = i % 2 == 0 ? Side.POOR : Side.RICH;
        boolean prisoner = i >= 2;
        int x = this.cardX(i);
        int y = this.cardY - (hover || sel ? 4 : 0);
        int w = this.cardW;
        int h = this.cardH;
        float time = this.ticks + partial;
        int edge = sel ? 0xFFFFFFFF : side == Side.RICH ? 0xFF8A6A10 : 0xFF4A3420;
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, edge);
        if (this.art[i]) {
            g.blit(RenderPipelines.GUI_TEXTURED, art(i), x, y, 0.0F, 0.0F, w, h, w, h);
        } else if (side == Side.RICH) {
            g.fillGradient(x, y, x + w, y + h, prisoner ? 0xFFB08A30 : 0xFFF2C230, prisoner ? 0xFF3A2A10 : 0xFF9A6A08);
        } else {
            g.fillGradient(x, y, x + w, y + h, prisoner ? 0xFF7A6A58 : 0xFFC49A62, prisoner ? 0xFF2A2420 : 0xFF8E6A3C);
        }
        if (prisoner && !this.art[i]) {
            // the stripes of the uniform
            for (int s = 0; s < h; s += 10) {
                g.fill(x, y + s, x + w, y + s + 4, 0x30000000);
            }
        }
        if (side == Side.RICH) {
            // a shine passes over the rich cards
            int shine = (int) ((time * 3.0F + i * 37) % (w + 80)) - 40;
            for (int k = 0; k < 18; k++) {
                int sx = x + shine + k;
                g.fill(Mth.clamp(sx, x, x + w), y, Mth.clamp(sx + 1, x, x + w), y + h, ARGB.color(36 - Math.abs(k - 9) * 4, 255, 255, 255));
            }
        }
        if (hover && !sel) {
            g.fill(x, y, x + w, y + h, 0x20FFFFFF);
        }
        // the title on a band
        g.fill(x, y + 4, x + w, y + 30, 0xA0000000);
        List<FormattedCharSequence> title = this.font.split(Component.translatable("prigioni.chooser." + CARDS[i])
                .withStyle(s -> s.withBold(true)), w - 6);
        int ty = y + (title.size() > 1 ? 7 : 12);
        for (FormattedCharSequence line : title) {
            g.centeredText(this.font, line, x + w / 2, ty, 0xFF000000 | side.colour);
            ty += 10;
        }
        // what it means, at the bottom
        List<FormattedCharSequence> text = this.font.split(Component.translatable("prigioni.chooser." + CARDS[i] + ".text"), w - 10);
        int lines = Math.min(text.size(), 6);
        int by = y + h - 18 - lines * 9;
        g.fill(x, by - 3, x + w, y + h - 14, 0xA0000000);
        for (int l = 0; l < lines; l++) {
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2.0F, by + l * 9);
            g.pose().scale(0.85F, 0.85F);
            g.centeredText(this.font, text.get(l), 0, 0, 0xFFE8E8E8);
            g.pose().popMatrix();
        }
        // who took it already
        List<String> who = this.taken.get(i);
        Component t = who.isEmpty() ? Component.translatable("prigioni.chooser.nobody")
                : Component.literal(String.join(", ", who));
        g.fill(x, y + h - 13, x + w, y + h, 0xD0000000);
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, y + h - 10);
        float sc = Math.min(0.85F, (w - 6.0F) / Math.max(1, this.font.width(t)));
        g.pose().scale(sc, sc);
        g.centeredText(this.font, t, 0, 0, who.isEmpty() ? 0xFF909090 : 0xFFFFFFFF);
        g.pose().popMatrix();
        g.text(this.font, Component.literal(String.valueOf(i + 1)), x + 3, y + 33, 0xB0FFFFFF);
    }
}
