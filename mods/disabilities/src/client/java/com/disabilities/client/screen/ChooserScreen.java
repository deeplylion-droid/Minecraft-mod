package com.disabilities.client.screen;

import com.disabilities.Disabilities;
import com.disabilities.client.Me;
import com.disabilities.condition.Condition;
import com.disabilities.net.Net;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The mandatory choice: 33 cards, pick from {@code min} to {@code max} (2-4 unless the operators
 * changed the rules) that go together and that nobody else has. Cannot be closed: it comes back until
 * the server confirms.
 */
public class ChooserScreen extends Screen {
    private static final int COLUMNS = 9;
    private static final int ROWS = 4;

    private long taken;
    private int min;
    private int max;
    /** Last time a click was refused because the hand was full (for the red counter). */
    private long fullAt;
    private final List<Condition> selected = new ArrayList<>();
    private boolean waiting;
    private Button confirm;
    private Button random;
    private Condition shown;

    // layout
    private int cardW;
    private int cardH;
    private int gridX;
    private int gridY;
    private int infoY;

    public ChooserScreen(long taken, int min, int max) {
        super(Component.translatable("disabilities.chooser.title"));
        this.taken = taken;
        this.min = Math.max(1, min);
        this.max = Math.max(this.min, max);
    }

    /** The server refused (someone took one of them meanwhile) or the rules changed: new list, choose again. */
    public void update(long taken, int min, int max) {
        this.taken = taken;
        this.min = Math.max(1, min);
        this.max = Math.max(this.min, max);
        this.waiting = false;
        this.selected.removeIf(c -> (taken & c.bit()) != 0);
        while (this.selected.size() > this.max) {
            this.selected.remove(this.selected.size() - 1);
        }
        this.updateButtons();
    }

    public static Identifier icon(Condition c) {
        return Disabilities.id("textures/gui/icons/" + c.id() + ".png");
    }

    @Override
    protected void init() {
        this.cardW = Math.max(40, Math.min(64, (this.width - 12) / COLUMNS));
        this.gridY = 29;
        this.cardH = Math.max(34, Math.min(50, (this.height - this.gridY - 4 - 54 - 28) / ROWS));
        int gridW = this.cardW * COLUMNS;
        this.gridX = (this.width - gridW) / 2;
        this.infoY = this.gridY + this.cardH * ROWS + 3;
        int buttonY = this.height - 26;
        this.random = this.addRenderableWidget(Button.builder(Component.translatable("disabilities.chooser.random"), b -> this.pickRandom())
                .bounds(this.width / 2 - 154, buttonY, 100, 20).build());
        this.confirm = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.confirm())
                .bounds(this.width / 2 - 50, buttonY, 204, 20).build());
        this.updateButtons();
    }

    private void updateButtons() {
        if (this.confirm == null) {
            return;
        }
        int n = this.selected.size();
        boolean ready = n >= this.min && n <= this.max;
        this.confirm.active = ready && !this.waiting;
        this.random.active = !this.waiting;
        Component label;
        if (this.waiting) {
            label = Component.translatable("disabilities.chooser.waiting");
        } else if (n < this.min) {
            label = Component.translatable(this.min - n == 1 ? "disabilities.chooser.need_one" : "disabilities.chooser.need", this.min - n);
        } else {
            label = Component.translatable("disabilities.chooser.confirm", n);
        }
        this.confirm.setMessage(label);
    }

    private Component rangeText() {
        return this.min == this.max ? Component.translatable("disabilities.chooser.exactly", this.min)
                : Component.translatable("disabilities.chooser.range", this.min, this.max);
    }

    private boolean blockedBySelection(Condition c) {
        for (Condition s : this.selected) {
            if (s != c && !s.compatibleWith(c)) {
                return true;
            }
        }
        return false;
    }

    private boolean isTaken(Condition c) {
        return (this.taken & c.bit()) != 0;
    }

    private void toggle(Condition c) {
        if (this.waiting || this.isTaken(c)) {
            return;
        }
        if (this.selected.remove(c)) {
            this.updateButtons();
            return;
        }
        // a card that does not go with one already chosen replaces it
        int replaced = 0;
        for (Condition s : this.selected) {
            if (!s.compatibleWith(c)) {
                replaced++;
            }
        }
        if (this.selected.size() - replaced >= this.max) {
            this.fullAt = System.currentTimeMillis();
            this.shown = c;
            return;
        }
        this.selected.removeIf(s -> !s.compatibleWith(c));
        this.selected.add(c);
        this.shown = c;
        this.updateButtons();
    }

    private long maskOf(List<Condition> list) {
        long mask = 0;
        for (Condition c : list) {
            mask |= c.bit();
        }
        return mask;
    }

    /**
     * Fewer than the minimum chosen: adds random ones that go with them up to the minimum. Otherwise:
     * a new random hand with the same number of cards.
     */
    private void pickRandom() {
        Random random = new Random();
        long free = Condition.allMask() & ~this.taken;
        long mask = -1;
        if (this.selected.size() < this.min) {
            long allowed = 0;
            for (Condition c : Condition.values()) {
                if ((free & c.bit()) != 0 && !this.selected.contains(c) && !this.blockedBySelection(c)) {
                    allowed |= c.bit();
                }
            }
            long more = Condition.randomSet(allowed, this.min - this.selected.size(), random);
            if (more >= 0) {
                mask = more | this.maskOf(this.selected);
            }
        }
        if (mask < 0) {
            int count = Math.max(this.min, Math.min(this.max, this.selected.size()));
            mask = Condition.randomSet(free, count, random);
        }
        if (mask < 0) {
            return;
        }
        List<Condition> keep = new ArrayList<>();
        for (Condition c : this.selected) {
            if ((mask & c.bit()) != 0) {
                keep.add(c);
            }
        }
        for (Condition c : Condition.values()) {
            if ((mask & c.bit()) != 0 && !keep.contains(c)) {
                keep.add(c);
            }
        }
        this.selected.clear();
        this.selected.addAll(keep);
        this.shown = this.selected.get(this.selected.size() - 1);
        this.updateButtons();
    }

    private void confirm() {
        if (this.selected.size() < this.min || this.selected.size() > this.max || this.waiting) {
            return;
        }
        long mask = 0;
        for (Condition c : this.selected) {
            mask |= c.bit();
        }
        this.waiting = true;
        this.updateButtons();
        ClientPlayNetworking.send(new Net.Choose(mask));
    }

    @Override
    public void tick() {
        if (Me.player() != null && Me.picks().settled()) {
            this.minecraft.gui.setScreen(null);
        }
    }

    /** The left edge of a row: the last one, not full, is centred. */
    private int rowX(int row) {
        int count = Math.min(COLUMNS, Condition.values().length - row * COLUMNS);
        return this.gridX + (COLUMNS - count) * this.cardW / 2;
    }

    private Condition cardAt(double mx, double my) {
        if (my < this.gridY) {
            return null;
        }
        int row = (int) ((my - this.gridY) / this.cardH);
        if (row >= ROWS) {
            return null;
        }
        int x0 = this.rowX(row);
        if (mx < x0) {
            return null;
        }
        int col = (int) ((mx - x0) / this.cardW);
        int index = row * COLUMNS + col;
        if (col >= COLUMNS || index >= Condition.values().length) {
            return null;
        }
        return Condition.byOrdinal(index);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Condition c = this.cardAt(event.x(), event.y());
        if (c != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.toggle(c);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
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
        boolean full = System.currentTimeMillis() - this.fullAt < 1500;
        Component title = this.title.copy().append(Component.literal("  ")).append(this.rangeText().copy()
                .withStyle(s -> s.withColor(full ? 0xFF5050 : 0xFFD24A)));
        g.centeredText(this.font, title, this.width / 2, 6, 0xFFFFFFFF);
        g.centeredText(this.font, com.disabilities.client.RerollClient.chooserSubtitle(), this.width / 2, 17, 0xFFB0B0B0);

        Condition hovered = this.cardAt(mouseX, mouseY);
        for (Condition c : Condition.values()) {
            int col = c.ordinal() % COLUMNS;
            int row = c.ordinal() / COLUMNS;
            int x = this.rowX(row) + col * this.cardW;
            int y = this.gridY + row * this.cardH;
            this.drawCard(g, c, x + 1, y + 1, this.cardW - 2, this.cardH - 2, c == hovered);
        }

        Condition info = hovered != null ? hovered : this.shown;
        if (info != null) {
            this.drawInfo(g, info);
        } else {
            g.centeredText(this.font, Component.translatable("disabilities.chooser.hint"), this.width / 2, this.infoY + 14, 0xFF909090);
        }
        if (hovered != null && this.isTaken(hovered)) {
            g.setTooltipForNextFrame(this.font, Component.translatable("disabilities.chooser.taken_tip"), mouseX, mouseY);
        } else if (hovered != null && full && !this.selected.contains(hovered)) {
            g.setTooltipForNextFrame(this.font, Component.translatable("disabilities.chooser.full", this.max), mouseX, mouseY);
        } else if (hovered != null && this.blockedBySelection(hovered) && !this.selected.contains(hovered)) {
            Condition other = this.selected.stream().filter(s -> !s.compatibleWith(hovered)).findFirst().orElse(null);
            if (other != null) {
                g.setTooltipForNextFrame(this.font, Component.translatable("disabilities.chooser.incompatible", other.displayName()), mouseX, mouseY);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void drawCard(GuiGraphicsExtractor g, Condition c, int x, int y, int w, int h, boolean hover) {
        boolean selected = this.selected.contains(c);
        boolean taken = this.isTaken(c);
        boolean blocked = !selected && this.blockedBySelection(c);
        int color = 0xFF000000 | c.color;
        int bg = selected ? ARGB.color(150, ARGB.scaleRGB(color, 0.35F)) : hover && !taken ? 0xB0303038 : 0x90101014;
        g.fill(x, y, x + w, y + h, bg);
        if (selected) {
            g.outline(x, y, w, h, color);
            g.outline(x + 1, y + 1, w - 2, h - 2, color);
        } else if (hover && !taken) {
            g.outline(x, y, w, h, 0xFFA0A0A0);
        } else {
            g.outline(x, y, w, h, 0xFF2A2A30);
        }
        boolean full = !selected && !taken && !blocked && this.selected.size() >= this.max;
        float alpha = taken ? 0.25F : blocked ? 0.45F : full ? 0.6F : 1.0F;
        int iconSize = h >= 46 ? 32 : h >= 38 ? 24 : 20;
        int ix = x + (w - iconSize) / 2;
        int iy = y + 3;
        g.blit(RenderPipelines.GUI_TEXTURED, icon(c), ix, iy, 0, 0, iconSize, iconSize, 16, 16, 16, 16, ARGB.white(alpha));
        Component name = Component.translatable("disabilities.condition." + c.id() + ".short");
        int textColor = taken ? 0xFF606060 : blocked ? 0xFF808080 : selected ? 0xFFFFFFFF : 0xFFD8D8D8;
        float scale = this.font.width(name) * 0.75F > w - 4 ? (w - 4) / (float) this.font.width(name) : 0.75F;
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, y + h - 4 - 9 * scale);
        g.pose().scale(scale, scale);
        g.centeredText(this.font, name, 0, 0, textColor);
        g.pose().popMatrix();
        if (taken) {
            Component label = Component.translatable("disabilities.chooser.taken_label");
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2.0F, iy + iconSize / 2.0F - 3);
            g.pose().scale(0.75F, 0.75F);
            g.centeredText(this.font, label, 0, 0, 0xFFFF5050);
            g.pose().popMatrix();
        }
        if (selected) {
            int index = this.selected.indexOf(c) + 1;
            g.text(this.font, Component.literal(String.valueOf(index)), x + 3, y + 3, color);
        }
    }

    private void drawInfo(GuiGraphicsExtractor g, Condition c) {
        int x = Math.max(8, this.gridX);
        int w = Math.min(this.width - 16, this.cardW * COLUMNS);
        int bottom = this.height - 28;
        g.fill(x, this.infoY, x + w, bottom, 0xA0000000);
        g.outline(x, this.infoY, w, bottom - this.infoY, 0xFF000000 | c.color);
        g.blit(RenderPipelines.GUI_TEXTURED, icon(c), x + 4, this.infoY + 3, 0, 0, 12, 12, 16, 16, 16, 16);
        g.text(this.font, c.displayName(), x + 20, this.infoY + 5, 0xFF000000 | c.color);
        float scale = 0.8F;
        int textW = (int) ((w - 12) / scale);
        int maxLines = (int) ((bottom - this.infoY - 19) / (9 * scale));
        java.util.List<FormattedCharSequence> you = this.font.split(Component.translatable("disabilities.chooser.you").append(c.forYou()), textW);
        java.util.List<FormattedCharSequence> others = this.font.split(Component.translatable("disabilities.chooser.others").append(c.forOthers()), textW);
        g.pose().pushMatrix();
        g.pose().translate(x + 6, this.infoY + 18);
        g.pose().scale(scale, scale);
        int line = 0;
        for (FormattedCharSequence l : you) {
            if (line >= maxLines) {
                break;
            }
            g.text(this.font, l, 0, line++ * 9, 0xFFE0E0E0);
        }
        for (FormattedCharSequence l : others) {
            if (line >= maxLines) {
                break;
            }
            g.text(this.font, l, 0, line++ * 9, 0xFF9AA8B8);
        }
        g.pose().popMatrix();
    }
}
