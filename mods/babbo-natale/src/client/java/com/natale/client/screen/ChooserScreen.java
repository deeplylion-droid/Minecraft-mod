package com.natale.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.natale.Natale;
import com.natale.client.Me;
import com.natale.net.Net;
import com.natale.role.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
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
import org.jspecify.annotations.Nullable;

/**
 * The choice at the first join: Santa (a big card on the left, there is only one) or one of the eight
 * elves (a 4 x 2 grid). Click a card (or press 1-9), then confirm. It cannot be closed: it comes back
 * until the server says the choice is done.
 */
public class ChooserScreen extends Screen {
    private static final int PORTRAIT_W = 96;
    private static final int PORTRAIT_H = 144;

    private int blocked;
    private List<String> holders;
    private @Nullable Role selected;
    private boolean waiting;
    private Button confirm;
    private Button random;
    private int ticks;

    private int top;
    private int unit;
    private int rowH;
    private int santaW;
    private int left;

    public ChooserScreen(int blocked, List<String> holders) {
        super(Component.translatable("natale.chooser.title"));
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

    public static Identifier portrait(Role role) {
        return Natale.id("textures/gui/roles/" + role.id() + ".png");
    }

    @Override
    protected void init() {
        this.top = 32;
        int bottom = this.height - 34;
        this.rowH = Math.max(60, (bottom - this.top) / 2);
        // Santa's card counts 1.35 elf cards
        this.unit = Mth.clamp((int) ((this.width - 20) / 5.35F), 54, 110);
        this.santaW = Math.round(this.unit * 1.35F);
        this.left = (this.width - this.santaW - 4 * this.unit) / 2;
        int buttonY = this.height - 28;
        this.random = this.addRenderableWidget(Button.builder(Component.translatable("natale.chooser.random"), b -> this.pickRandom())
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
        this.confirm.setMessage(this.waiting ? Component.translatable("natale.chooser.waiting")
                : this.selected == null ? Component.translatable("natale.chooser.pick")
                : Component.translatable("natale.chooser.confirm", this.selected.title()));
    }

    private boolean isBlocked(Role r) {
        return (this.blocked & (1 << r.ordinal())) != 0;
    }

    private String holder(Role r) {
        return this.holders != null && r.ordinal() < this.holders.size() ? this.holders.get(r.ordinal()) : "";
    }

    private void select(@Nullable Role r) {
        if (r == null || this.waiting || this.isBlocked(r)) {
            return;
        }
        this.selected = r;
        this.updateButtons();
    }

    private void pickRandom() {
        List<Role> free = new ArrayList<>();
        for (Role r : Role.values()) {
            if (!this.isBlocked(r)) {
                free.add(r);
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

    /** Card bounds: x, y, w, h. */
    private int[] bounds(Role r) {
        if (r.isSanta()) {
            return new int[] {this.left, this.top, this.santaW, this.rowH * 2};
        }
        int i = r.ordinal() - 1;
        return new int[] {this.left + this.santaW + (i % 4) * this.unit, this.top + (i / 4) * this.rowH, this.unit, this.rowH};
    }

    private @Nullable Role cardAt(double mx, double my) {
        for (Role r : Role.values()) {
            int[] b = this.bounds(r);
            if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                return r;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Role r = this.cardAt(event.x(), event.y());
        if (r != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.select(r);
            if (doubleClick && this.selected == r) {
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
        if (key >= InputConstants.KEY_1 && key < InputConstants.KEY_1 + Role.values().length) {
            this.select(Role.byOrdinal(key - InputConstants.KEY_1));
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
        g.centeredText(this.font, this.title, this.width / 2, 7, 0xFFFFE070);
        g.centeredText(this.font, Component.translatable("natale.chooser.subtitle"), this.width / 2, 19, 0xFFC8C8C8);
        Role hovered = this.cardAt(mouseX, mouseY);
        for (Role r : Role.values()) {
            int[] b = this.bounds(r);
            this.drawCard(g, r, b[0] + 2, b[1] + 2, b[2] - 4, b[3] - 4, r == hovered, a);
        }
        if (hovered != null) {
            Component tip = this.isBlocked(hovered) ? Component.translatable("natale.chooser.taken_tip", this.holder(hovered))
                    : Component.translatable(hovered.isSanta() ? "natale.role.babbo.tip" : "natale.role.elf.tip");
            List<FormattedCharSequence> lines = new ArrayList<>(this.font.split(tip, 230));
            g.setTooltipForNextFrame(lines, mouseX, mouseY);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void drawCard(GuiGraphicsExtractor g, Role r, int x, int y, int w, int h, boolean hover, float partial) {
        boolean selected = r == this.selected;
        boolean blocked = this.isBlocked(r);
        int color = 0xFF000000 | r.color;
        int bg = selected ? ARGB.color(190, ARGB.scaleRGB(color, 0.35F)) : hover && !blocked ? 0xC0303038 : 0xA0101014;
        g.fill(x, y, x + w, y + h, bg);
        if (selected) {
            g.outline(x, y, w, h, color);
            g.outline(x + 1, y + 1, w - 2, h - 2, 0xFF000000 | r.accent);
        } else {
            g.outline(x, y, w, h, hover && !blocked ? 0xFFA0A0A0 : 0xFF2A2A30);
        }
        float alpha = blocked ? 0.3F : 1.0F;
        // the portrait: as tall as the card allows, under the name and the line
        int textH = r.isSanta() ? 38 : 26;
        int ph = Math.max(20, h - textH - 6);
        int pw = ph * PORTRAIT_W / PORTRAIT_H;
        if (pw > w - 6) {
            pw = w - 6;
            ph = pw * PORTRAIT_H / PORTRAIT_W;
        }
        float bob = selected ? Mth.sin((this.ticks + partial) * 0.25F) * 1.5F : 0.0F;
        int px = x + (w - pw) / 2;
        int py = y + 3 + Math.round(bob);
        g.blit(RenderPipelines.GUI_TEXTURED, portrait(r), px, py, 0, 0, pw, ph, PORTRAIT_W, PORTRAIT_H, PORTRAIT_W, PORTRAIT_H, ARGB.white(alpha));
        int textY = y + h - textH + 2;
        Component name = r.isSanta() ? r.title() : Component.translatable("natale.role." + r.id() + ".card");
        g.centeredText(this.font, name, x + w / 2, textY, blocked ? 0xFF707070 : ARGB.scaleRGB(color, 1.0F) | 0xFF000000);
        textY += 11;
        float scale = 0.7F;
        List<FormattedCharSequence> lines = this.font.split(Component.translatable("natale.role." + r.id() + ".short"), (int) ((w - 6) / scale));
        int maxLines = r.isSanta() ? 3 : 2;
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, textY);
        g.pose().scale(scale, scale);
        for (int i = 0; i < lines.size() && i < maxLines; i++) {
            g.centeredText(this.font, lines.get(i), 0, i * 9, blocked ? 0xFF606060 : 0xFFD8D8D8);
        }
        g.pose().popMatrix();
        String who = this.holder(r);
        if (!who.isEmpty()) {
            Component label = Component.translatable(blocked ? "natale.chooser.taken_label" : "natale.chooser.also", who);
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2.0F, py + ph / 2.0F);
            g.pose().scale(scale, scale);
            int lw = this.font.width(label);
            g.fill(-lw / 2 - 2, -2, lw / 2 + 2, 9, 0xC0000000);
            g.centeredText(this.font, label, 0, 0, blocked ? 0xFFFF6060 : 0xFFB0B0B0);
            g.pose().popMatrix();
        }
        g.text(this.font, Component.literal(String.valueOf(r.ordinal() + 1)), x + 3, y + 3, 0xFF909090);
    }
}
