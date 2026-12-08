package com.limiti.client.screen;

import com.limiti.Limiti;
import com.limiti.client.Me;
import com.limiti.client.guide.GuideClient;
import com.limiti.guide.Route;
import com.limiti.limit.Limit;
import com.limiti.net.Net;
import com.mojang.blaze3d.platform.InputConstants;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The mandatory choice at the start: four big cards (blind, deaf, mute, tied hands). Click one, then
 * confirm. It cannot be closed: it comes back until the server says the choice is done.
 */
public class ChooserScreen extends Screen {
    private int blocked;
    private List<String> holders;
    private Limit selected;
    private boolean waiting;
    private Button confirm;
    private Button random;
    private int ticks;

    private int cardW;
    private int cardH;
    private int gridX;
    private int gridY;

    public ChooserScreen(int blocked, List<String> holders) {
        super(Component.translatable("limiti.chooser.title"));
        this.blocked = blocked;
        this.holders = holders;
    }

    /** New state from the server (someone else picked meanwhile, or the choice was refused). */
    public void update(int blocked, List<String> holders) {
        this.blocked = blocked;
        this.holders = holders;
        this.waiting = false;
        if (this.selected != null && this.isBlocked(this.selected)) {
            this.selected = null;
        }
        this.updateButtons();
    }

    public static Identifier icon(Limit l) {
        return Limiti.id("textures/gui/limits/" + l.id() + ".png");
    }

    @Override
    protected void init() {
        int n = Limit.values().length;
        this.cardW = Mth.clamp((this.width - 24) / n, 70, 120);
        this.gridX = (this.width - this.cardW * n) / 2;
        this.gridY = 34;
        this.cardH = Mth.clamp(this.height - this.gridY - 40, 110, 190);
        int buttonY = this.height - 28;
        this.random = this.addRenderableWidget(Button.builder(Component.translatable("limiti.chooser.random"), b -> this.pickRandom())
                .bounds(this.width / 2 - 154, buttonY, 100, 20).build());
        this.confirm = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.confirm())
                .bounds(this.width / 2 - 50, buttonY, 204, 20).build());
        this.updateButtons();
    }

    private void updateButtons() {
        if (this.confirm == null) {
            return;
        }
        this.confirm.active = this.selected != null && !this.waiting;
        this.random.active = !this.waiting;
        this.confirm.setMessage(this.waiting ? Component.translatable("limiti.chooser.waiting")
                : this.selected == null ? Component.translatable("limiti.chooser.pick")
                : Component.translatable("limiti.chooser.confirm", this.selected.displayName()));
    }

    private boolean isBlocked(Limit l) {
        return (this.blocked & l.bit()) != 0;
    }

    private String holder(Limit l) {
        return this.holders != null && l.ordinal() < this.holders.size() ? this.holders.get(l.ordinal()) : "";
    }

    private void select(Limit l) {
        if (this.waiting || this.isBlocked(l)) {
            return;
        }
        this.selected = l;
        this.updateButtons();
    }

    private void pickRandom() {
        List<Limit> free = new ArrayList<>();
        for (Limit l : Limit.values()) {
            if (!this.isBlocked(l)) {
                free.add(l);
            }
        }
        if (!free.isEmpty()) {
            this.select(free.get(new Random().nextInt(free.size())));
        }
    }

    private void confirm() {
        if (this.selected == null || this.waiting) {
            return;
        }
        this.waiting = true;
        this.updateButtons();
        ClientPlayNetworking.send(new Net.Choose(this.selected.ordinal()));
    }

    @Override
    public void tick() {
        this.ticks++;
        if (Me.player() != null && Me.choice().settled()) {
            this.minecraft.gui.setScreen(null);
        }
    }

    private Limit cardAt(double mx, double my) {
        if (mx < this.gridX || my < this.gridY || my >= this.gridY + this.cardH) {
            return null;
        }
        int col = (int) ((mx - this.gridX) / this.cardW);
        return col < Limit.values().length ? Limit.byOrdinal(col) : null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Limit l = this.cardAt(event.x(), event.y());
        if (l != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.select(l);
            if (doubleClick && this.selected == l) {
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
        int key = event.key();
        if (key >= InputConstants.KEY_1 && key < InputConstants.KEY_1 + Limit.values().length) {
            this.select(Limit.byOrdinal(key - InputConstants.KEY_1));
            return true;
        }
        if (event.isConfirmation() && this.confirm.active) {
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
        g.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        g.centeredText(this.font, Component.translatable(GuideClient.route() == Route.WARDEN ? "limiti.chooser.subtitle.warden" : "limiti.chooser.subtitle"),
                this.width / 2, 20, 0xFFB0B0B0);
        Limit hovered = this.cardAt(mouseX, mouseY);
        for (Limit l : Limit.values()) {
            int x = this.gridX + l.ordinal() * this.cardW;
            this.drawCard(g, l, x + 3, this.gridY, this.cardW - 6, this.cardH, l == hovered, a);
        }
        if (hovered != null && this.isBlocked(hovered)) {
            g.setTooltipForNextFrame(this.font, Component.translatable("limiti.chooser.taken_tip", this.holder(hovered)), mouseX, mouseY);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void drawCard(GuiGraphicsExtractor g, Limit l, int x, int y, int w, int h, boolean hover, float partial) {
        boolean selected = l == this.selected;
        boolean blocked = this.isBlocked(l);
        int color = 0xFF000000 | l.color;
        int bg = selected ? ARGB.color(170, ARGB.scaleRGB(color, 0.32F)) : hover && !blocked ? 0xC0303038 : 0xA0101014;
        g.fill(x, y, x + w, y + h, bg);
        if (selected) {
            g.outline(x, y, w, h, color);
            g.outline(x + 1, y + 1, w - 2, h - 2, color);
        } else {
            g.outline(x, y, w, h, hover && !blocked ? 0xFFA0A0A0 : 0xFF2A2A30);
        }
        float alpha = blocked ? 0.3F : 1.0F;
        int iconSize = Math.min(64, w - 16);
        float bob = selected ? Mth.sin((this.ticks + partial) * 0.25F) * 2.0F : 0.0F;
        int ix = x + (w - iconSize) / 2;
        int iy = y + 8 + Math.round(bob);
        g.blit(RenderPipelines.GUI_TEXTURED, icon(l), ix, iy, 0, 0, iconSize, iconSize, 32, 32, 32, 32, ARGB.white(alpha));
        int textY = y + 14 + iconSize;
        g.centeredText(this.font, l.displayName(), x + w / 2, textY, blocked ? 0xFF707070 : color);
        textY += 13;
        // what it means, small
        float scale = 0.75F;
        List<FormattedCharSequence> lines = this.font.split(l.forYou(), (int) ((w - 8) / scale));
        int maxLines = (int) ((y + h - 16 - textY) / (9 * scale));
        g.pose().pushMatrix();
        g.pose().translate(x + 4, textY);
        g.pose().scale(scale, scale);
        for (int i = 0; i < lines.size() && i < maxLines; i++) {
            g.text(this.font, lines.get(i), 0, i * 9, blocked ? 0xFF606060 : 0xFFD8D8D8);
        }
        g.pose().popMatrix();
        String who = this.holder(l);
        if (!who.isEmpty()) {
            Component label = Component.translatable(blocked ? "limiti.chooser.taken_label" : "limiti.chooser.also", who);
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2.0F, y + h - 11);
            g.pose().scale(scale, scale);
            g.centeredText(this.font, label, 0, 0, blocked ? 0xFFFF6060 : 0xFF909090);
            g.pose().popMatrix();
        }
        g.text(this.font, Component.literal(String.valueOf(l.ordinal() + 1)), x + 4, y + 4, 0xFF808080);
    }
}
