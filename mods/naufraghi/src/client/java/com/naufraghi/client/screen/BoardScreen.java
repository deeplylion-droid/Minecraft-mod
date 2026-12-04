package com.naufraghi.client.screen;

import com.naufraghi.Naufraghi;
import com.naufraghi.client.quest.ClientQuests;
import com.naufraghi.net.Net;
import com.naufraghi.quest.Chapters;
import com.naufraghi.shell.ShellKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The board read up close: a board of driftwood with two sheets of parchment nailed on it. On the
 * left the collection (the shells found, a "?" for the others, and for the one under the mouse its
 * name, how rare it is and where the sea leaves it); on the right what Tobia wants now, with the
 * progress and the reward, the request of the day, and the numbers of the group.
 */
public class BoardScreen extends Screen {
    private static final Identifier TEXTURE = Naufraghi.id("textures/gui/board_screen.png");
    private static final int TEX_W = 512;
    private static final int TEX_H = 256;
    /** The board in the texture, and where its sheets are written on. */
    private static final int W = 380;
    private static final int H = 230;
    private static final int LEFT_X = 24;
    private static final int LEFT_W = 146;
    private static final int RIGHT_X = 204;
    private static final int RIGHT_W = 158;
    private static final int TITLE_Y = 26;
    private static final int GRID_X = 24;
    private static final int GRID_Y = 52;
    private static final int GRID_STEP = 30;
    private static final int FOOT_Y = 216;
    private static final int INK = 0xFF3B2A1A;
    private static final int INK_SOFT = 0xFF6E5638;
    private static final int GOLD = 0xFFB07A12;
    private static final int[] TIER = {0xFF8A7A5A, 0xFF4E8F3A, 0xFF3A76B0, 0xFFB07A12};

    private int left;
    private int top;

    public BoardScreen() {
        super(Component.translatable("naufraghi.board.title"));
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = Math.max(2, (this.height - H - 24) / 2);
        if (this.top + H + 23 <= this.height) {
            this.addRenderableWidget(
                    Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(this.width / 2 - 40, this.top + H + 2, 80, 20).build());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        // a click off the board puts it away
        if (event.x() < this.left || event.x() >= this.left + W || event.y() < this.top || event.y() >= this.top + H) {
            this.onClose();
            return true;
        }
        return false;
    }

    private void sprite(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.left + x, this.top + y, u, v, w, h, w, h, TEX_W, TEX_H, -1);
    }

    private void text(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.text(this.font, text, this.left + x, this.top + y, color, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Net.QuestState q = ClientQuests.state;
        this.sprite(g, 0, 0, 0, 0, W, H);
        this.shells(g, q, mouseX - this.left, mouseY - this.top);
        this.missions(g, q);
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void shells(GuiGraphicsExtractor g, Net.QuestState q, int mouseX, int mouseY) {
        this.text(g, Component.translatable("naufraghi.board.shells", Integer.bitCount(q.shells()), ShellKind.COUNT), LEFT_X, TITLE_Y, INK);
        ShellKind hover = null;
        for (ShellKind k : ShellKind.ALL) {
            int sx = GRID_X + (k.ordinal() % ShellKind.ROW) * GRID_STEP;
            int sy = GRID_Y + k.row() * GRID_STEP;
            boolean found = (q.shells() & k.bit()) != 0;
            if (found) {
                this.sprite(g, sx, sy, 384, 0, 26, 26);
                g.item(ClientQuests.shell(k.ordinal()), this.left + sx + 5, this.top + sy + 5);
            } else {
                this.sprite(g, sx + 5, sy + 5, 384, 28, 16, 16);
            }
            // how rare: a dot in the corner
            this.sprite(g, sx + 19, sy + 19, 384 + 8 * k.tier.ordinal(), 70, 6, 6);
            if (mouseX >= sx && mouseX < sx + 26 && mouseY >= sy && mouseY < sy + 26) {
                hover = k;
                this.sprite(g, sx, sy, 412, 0, 26, 26);
            }
        }
        // a tick at the end of a complete row
        for (int row = 0; row < 3; row++) {
            if ((q.rows() & (1 << row)) != 0) {
                this.sprite(g, 171, GRID_Y + 5 + GRID_STEP * row, 402, 28, 16, 16);
            }
        }
        int y = 152;
        if (hover != null) {
            boolean found = (q.shells() & hover.bit()) != 0;
            Component name = found ? new ItemStack(hover.item()).getHoverName() : Component.translatable("naufraghi.board.unknown");
            this.text(g, name, LEFT_X, y, INK);
            this.text(g, Component.translatable("naufraghi.shell.tier." + hover.tier.name().toLowerCase(java.util.Locale.ROOT)), LEFT_X, y + 10,
                    TIER[hover.tier.ordinal()]);
            this.paragraph(g, Component.translatable("naufraghi.shell.where." + hover.id), LEFT_X, y + 22, LEFT_W, INK_SOFT);
        } else {
            this.paragraph(g, Component.translatable("naufraghi.board.shells.hint"), LEFT_X, y, LEFT_W, INK_SOFT);
        }
    }

    private void missions(GuiGraphicsExtractor g, Net.QuestState q) {
        int x = RIGHT_X;
        this.text(g, Component.translatable("naufraghi.board.requests"), x, TITLE_Y, INK);
        int y = 46;
        Chapters.Chapter c = q.chapter() >= 0 && q.chapter() < Chapters.ALL.size() ? Chapters.ALL.get(q.chapter()) : null;
        if (c == null) {
            y = this.paragraph(g, Component.translatable("naufraghi.chapter.none.text"), x, y, RIGHT_W, INK) + 4;
        } else {
            this.text(g, Component.translatable("naufraghi.board.chapter", q.chapter() + 1, Chapters.ALL.size()), x, y, INK_SOFT);
            this.text(g, Component.translatable("naufraghi.chapter." + c.id() + ".title"), x, y + 10, GOLD);
            y = this.paragraph(g, Component.translatable("naufraghi.chapter." + c.id() + ".text"), x, y + 22, RIGHT_W, INK) + 2;
            // what he wants, how far you are, what he gives
            this.sprite(g, x, y, 384, 90, 26, 26);
            g.item(new ItemStack(c.icon()), this.left + x + 5, this.top + y + 5);
            this.bar(g, x + 32, y + 2, q.progress(), c.count(), q.done());
            if (!c.rewards().isEmpty()) {
                Component label = Component.translatable("naufraghi.board.reward");
                this.text(g, label, x + 32, y + 15, INK_SOFT);
                int rx = Math.max(x + 78, x + 32 + this.font.width(label) + 4);
                int n = c.rewards().size();
                int step = n > 1 ? Math.min(22, (x + RIGHT_W - 20 - rx) / (n - 1)) : 22;
                for (Chapters.Reward r : c.rewards()) {
                    ItemStack s = r.stack();
                    this.sprite(g, rx, y + 10, 412, 93, 20, 20);
                    g.item(s, this.left + rx + 2, this.top + y + 12);
                    g.itemDecorations(this.font, s, this.left + rx + 2, this.top + y + 12);
                    rx += step;
                }
            }
            y += 34;
        }
        this.sprite(g, x, y, 0, 232, RIGHT_W, 8);
        y += 9;
        this.text(g, Component.translatable("naufraghi.board.daily"), x, y, INK);
        y += 10;
        Chapters.Daily d = q.daily() >= 0 && q.daily() < Chapters.DAILIES.size() ? Chapters.DAILIES.get(q.daily()) : null;
        if (d == null) {
            y = this.paragraph(g, Component.translatable("naufraghi.daily.none"), x, y, RIGHT_W, INK_SOFT);
        } else {
            y = this.paragraph(g, Component.translatable("naufraghi.daily." + d.id(), d.count()), x, y, RIGHT_W, INK);
            this.sprite(g, x, y, 384, 90, 26, 26);
            g.item(new ItemStack(d.icon()), this.left + x + 5, this.top + y + 5);
            this.bar(g, x + 32, y + 9, q.dailyProgress(), d.count(), q.dailyDone());
            y += 27;
        }
        // the group's numbers at the foot of the sheet: all of them if there is room, else the short line
        List<FormattedCharSequence> lines = this.font.split(Component.translatable("naufraghi.board.stats", q.day(), q.sharks(), q.anacondas(), q.deaths()),
                RIGHT_W);
        if (y + lines.size() * 9 > FOOT_Y) {
            lines = this.font.split(Component.translatable("naufraghi.board.stats.short", q.day(), q.sharks(), q.deaths()), RIGHT_W);
        }
        int sy = FOOT_Y - lines.size() * 9;
        if (sy >= y - 1) {
            for (FormattedCharSequence line : lines) {
                g.text(this.font, line, this.left + x, this.top + sy, INK_SOFT, false);
                sy += 9;
            }
        }
    }

    /** A bar of 100 px with its count after it, or a tick when it is done. */
    private void bar(GuiGraphicsExtractor g, int x, int y, int value, int max, boolean done) {
        this.sprite(g, x, y, 384, 48, 100, 8);
        float progress = Math.min(1.0F, value / (float) Math.max(1, max));
        if (progress > 0.0F) {
            this.sprite(g, x, y, 384, done ? 78 : 58, 1 + Math.round(98.0F * progress), 8);
        }
        if (done) {
            this.sprite(g, x + 104, y - 4, 402, 28, 16, 16);
        } else {
            this.text(g, Component.literal(Math.min(value, max) + "/" + max), x + 104, y, INK);
        }
    }

    private int paragraph(GuiGraphicsExtractor g, Component text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : this.font.split(text, w)) {
            g.text(this.font, line, this.left + x, this.top + y, color, false);
            y += 9;
        }
        return y;
    }
}
