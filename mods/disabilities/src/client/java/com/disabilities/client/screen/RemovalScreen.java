package com.disabilities.client.screen;

import com.disabilities.client.Dyslexia;
import com.disabilities.client.Me;
import com.disabilities.client.hud.AllHud;
import com.disabilities.condition.AllHand;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.net.AllNet;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;

/**
 * "Every disability at once" (1.3.0), after a death: all the cards still in the hand, choose the one to throw away for
 * good. A click marks it, the button (or Enter, or a second click) throws it. Cannot be closed: it comes back until the
 * server has the answer.
 */
public class RemovalScreen extends Screen {
    private static final int COLUMNS = 9;
    private static final int ROWS = 4;

    private Condition chosen;
    private boolean waiting;
    private int age;
    private Button throwAway;

    private int cardW;
    private int cardH;
    private int gridX;
    private int gridY;
    private int infoY;

    public RemovalScreen() {
        super(Dyslexia.plain(Component.translatable("disabilities.all.removal.title")));
    }

    /** The server wants (another) answer. */
    public void again() {
        this.waiting = false;
        this.chosen = null;
        this.button();
    }

    private static AllHand hand() {
        return Me.player() == null ? AllHand.NONE : ModData.hand(Me.player());
    }

    @Override
    protected void init() {
        this.cardW = Math.max(40, Math.min(64, (this.width - 12) / COLUMNS));
        this.gridY = 31;
        this.cardH = Math.max(34, Math.min(50, (this.height - this.gridY - 4 - 54 - 28) / ROWS));
        this.gridX = (this.width - this.cardW * COLUMNS) / 2;
        this.infoY = this.gridY + this.cardH * ROWS + 3;
        this.throwAway = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.send())
                .bounds(this.width / 2 - 110, this.height - 26, 220, 20).build());
        this.button();
    }

    private void button() {
        if (this.throwAway == null) {
            return;
        }
        this.throwAway.active = this.chosen != null && !this.waiting;
        this.throwAway.setMessage(Dyslexia.plain(this.waiting ? Component.translatable("disabilities.chooser.waiting")
                : this.chosen == null ? Component.translatable("disabilities.all.removal.pick")
                : Component.translatable("disabilities.all.removal.throw", this.chosen.displayName())));
    }

    private void send() {
        if (this.chosen == null || this.waiting) {
            return;
        }
        this.waiting = true;
        this.button();
        ClientPlayNetworking.send(new AllNet.Remove(this.chosen.ordinal()));
    }

    private boolean has(Condition c) {
        return (hand().pool() & c.bit()) != 0L;
    }

    @Override
    public void tick() {
        this.age++;
        AllHand hand = hand();
        if (Me.player() != null && (!hand.in() || hand.owed() == 0)) {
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
        if (row >= ROWS || mx < this.rowX(row)) {
            return null;
        }
        int col = (int) ((mx - this.rowX(row)) / this.cardW);
        return col >= COLUMNS ? null : Condition.byOrdinal(row * COLUMNS + col);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Condition c = this.cardAt(event.x(), event.y());
        if (c != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            // a moment to see the screen: whoever was hitting something does not throw a card by mistake
            if (this.has(c) && !this.waiting && this.age > 8) {
                if (doubleClick && this.chosen == c) {
                    this.send();
                } else {
                    this.chosen = c;
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
                    this.button();
                }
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
        if (event.isConfirmation() && this.chosen != null) {
            this.send();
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
        AllHand hand = hand();
        long active = Me.picks().mask();
        g.pose().pushMatrix();
        g.pose().translate(this.width / 2.0F, 5.0F);
        g.pose().scale(1.4F, 1.4F);
        g.centeredText(this.font, hand.owed() > 1 ? Dyslexia.plain(Component.translatable("disabilities.all.removal.title_many", hand.owed())) : this.title, 0, 0,
                0xFFFF6A5A);
        g.pose().popMatrix();
        g.centeredText(this.font, Dyslexia.plain(Component.translatable("disabilities.all.removal.subtitle", hand.deaths(), hand.left())), this.width / 2, 20,
                0xFFC8C8C8);
        Condition hovered = this.cardAt(mouseX, mouseY);
        for (Condition c : Condition.values()) {
            int row = c.ordinal() / COLUMNS;
            this.card(g, c, this.rowX(row) + c.ordinal() % COLUMNS * this.cardW + 1, this.gridY + row * this.cardH + 1, this.cardW - 2, this.cardH - 2,
                    c == hovered, (hand.pool() & c.bit()) != 0L, (active & c.bit()) != 0L);
        }
        Condition info = hovered != null && this.has(hovered) ? hovered : this.chosen;
        if (info != null) {
            this.info(g, info, (active & info.bit()) != 0L);
        } else {
            g.centeredText(this.font, Dyslexia.plain(Component.translatable("disabilities.all.removal.hint")), this.width / 2, this.infoY + 14, 0xFF909090);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void card(GuiGraphicsExtractor g, Condition c, int x, int y, int w, int h, boolean hover, boolean has, boolean active) {
        boolean mine = c == this.chosen;
        int color = 0xFF000000 | c.color;
        g.fill(x, y, x + w, y + h, !has ? 0x60101014 : mine ? 0xB0501010 : hover ? 0xB0303038 : 0x90101014);
        g.outline(x, y, w, h, !has ? 0xFF202024 : mine ? 0xFFFF4040 : hover ? 0xFFA0A0A0 : ARGB.color(170, ARGB.scaleRGB(color, 0.6F)));
        int size = h >= 46 ? 32 : h >= 38 ? 24 : 20;
        int ix = x + (w - size) / 2;
        int iy = y + 3;
        g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.icon(c), ix, iy, 0, 0, size, size, 16, 16, 16, 16, ARGB.white(!has ? 0.16F : active ? 1.0F : 0.6F));
        if (mine) {
            AllHud.cross(g, ix, iy, size, 1.0F, 1.0F);
        }
        Component name = Dyslexia.plain(Component.translatable("disabilities.condition." + c.id() + ".short"));
        float scale = Math.min(0.75F, (w - 4) / (float) Math.max(1, this.font.width(name)));
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, y + h - 4 - 9 * scale);
        g.pose().scale(scale, scale);
        g.centeredText(this.font, name, 0, 0, !has ? 0xFF505050 : mine ? 0xFFFFFFFF : 0xFFD8D8D8);
        g.pose().popMatrix();
        Component tag = !has ? Dyslexia.plain(Component.translatable("disabilities.all.removal.gone")) : active ? null
                : Dyslexia.plain(Component.translatable("disabilities.all.removal.resting"));
        if (tag != null) {
            g.pose().pushMatrix();
            g.pose().translate(x + w - 3.0F - this.font.width(tag) * 0.5F, y + 3.0F);
            g.pose().scale(0.5F, 0.5F);
            g.text(this.font, tag, 0, 0, has ? 0xFFB0B0B0 : 0xFF60C060);
            g.pose().popMatrix();
        }
    }

    private void info(GuiGraphicsExtractor g, Condition c, boolean active) {
        int x = Math.max(8, this.gridX);
        int w = Math.min(this.width - 16, this.cardW * COLUMNS);
        int bottom = this.height - 28;
        g.fill(x, this.infoY, x + w, bottom, 0xA0000000);
        g.outline(x, this.infoY, w, bottom - this.infoY, 0xFF000000 | c.color);
        g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.icon(c), x + 4, this.infoY + 3, 0, 0, 12, 12, 16, 16, 16, 16);
        Component title = Dyslexia.plain(active ? c.displayName() : c.displayName().append(Component.translatable("disabilities.all.removal.resting_info")));
        g.text(this.font, title, x + 20, this.infoY + 5, 0xFF000000 | c.color);
        float scale = 0.8F;
        int line = 0;
        int most = (int) ((bottom - this.infoY - 19) / (9 * scale));
        g.pose().pushMatrix();
        g.pose().translate(x + 6, this.infoY + 18);
        g.pose().scale(scale, scale);
        for (FormattedCharSequence l : this.font.split(Dyslexia.plain(c.forYou()), (int) ((w - 12) / scale))) {
            if (line >= most) {
                break;
            }
            g.text(this.font, l, 0, line++ * 9, 0xFFE0E0E0);
        }
        g.pose().popMatrix();
    }
}
