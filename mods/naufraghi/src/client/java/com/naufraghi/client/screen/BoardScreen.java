package com.naufraghi.client.screen;

import com.naufraghi.client.quest.ClientQuests;
import com.naufraghi.net.Net;
import com.naufraghi.quest.Chapters;
import com.naufraghi.shell.ShellKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The board read up close: on the left the collection (the shells found, a "?" for the others, and
 * for the one under the mouse its name, how rare it is and where the sea leaves it); on the right
 * what Tobia wants now, with the progress and the reward, the request of the day, and the numbers
 * of the group.
 */
public class BoardScreen extends Screen {
    private static final int PAGE_W = 168;
    private static final int PAGE_H = 200;
    private static final int PAPER = 0xFFE9D9B4;
    private static final int PAPER_DARK = 0xFFD8C49A;
    private static final int SLOT = 0xFFCDB688;
    private static final int SLOT_FOUND = 0xFFF3E7C6;
    private static final int INK = 0xFF3B2A1A;
    private static final int INK_SOFT = 0xFF6E5638;
    private static final int GOLD = 0xFFB07A12;
    private static final int GREEN = 0xFF4E8F3A;
    private static final int[] TIER = {0xFF8A7A5A, 0xFF4E8F3A, 0xFF3A76B0, 0xFFB07A12};

    public BoardScreen() {
        super(Component.translatable("naufraghi.board.title"));
    }

    @Override
    protected void init() {
        int y = (this.height + PAGE_H) / 2 - 2;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(this.width / 2 - 40, y, 80, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Net.QuestState q = ClientQuests.state;
        int cx = this.width / 2;
        int top = (this.height - PAGE_H) / 2 - 12;
        // a wooden board, two sheets of parchment nailed on it
        g.fill(cx - PAGE_W - 12, top - 8, cx + PAGE_W + 12, top + PAGE_H + 8, 0xFF4A3220);
        g.fill(cx - PAGE_W - 10, top - 6, cx + PAGE_W + 10, top + PAGE_H + 6, 0xFF7A5232);
        for (int i = 0; i < 6; i++) {
            g.fill(cx - PAGE_W - 10, top - 6 + i * 36, cx + PAGE_W + 10, top - 5 + i * 36, 0xFF5E3E26);
        }
        g.fill(cx - PAGE_W, top, cx - 3, top + PAGE_H, PAPER);
        g.fill(cx + 3, top, cx + PAGE_W, top + PAGE_H, PAPER);
        g.fill(cx - PAGE_W, top + PAGE_H - 3, cx - 3, top + PAGE_H, PAPER_DARK);
        g.fill(cx + 3, top + PAGE_H - 3, cx + PAGE_W, top + PAGE_H, PAPER_DARK);
        for (int[] nail : new int[][]{{cx - PAGE_W + 4, top + 4}, {cx - 9, top + 4}, {cx + 7, top + 4}, {cx + PAGE_W - 6, top + 4}}) {
            g.fill(nail[0], nail[1], nail[0] + 3, nail[1] + 3, 0xFF3A3A3A);
            g.fill(nail[0], nail[1], nail[0] + 1, nail[1] + 1, 0xFF9A9A9A);
        }
        this.shells(g, q, cx - PAGE_W + 10, top + 12, mouseX, mouseY);
        this.missions(g, q, cx + 13, top + 12, PAGE_W - 24);
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void shells(GuiGraphicsExtractor g, Net.QuestState q, int x, int y, int mouseX, int mouseY) {
        int w = PAGE_W - 20;
        Component title = Component.translatable("naufraghi.board.shells", Integer.bitCount(q.shells()), ShellKind.COUNT);
        g.text(this.font, title, x, y, INK, false);
        g.fill(x, y + 11, x + w, y + 12, INK_SOFT);
        int gx = x + (w - 5 * 28) / 2;
        int gy = y + 20;
        ShellKind hover = null;
        for (ShellKind k : ShellKind.ALL) {
            int sx = gx + (k.ordinal() % ShellKind.ROW) * 28;
            int sy = gy + k.row() * 30;
            boolean found = (q.shells() & k.bit()) != 0;
            g.fill(sx, sy, sx + 26, sy + 26, INK_SOFT);
            g.fill(sx + 1, sy + 1, sx + 25, sy + 25, found ? SLOT_FOUND : SLOT);
            g.fill(sx + 1, sy + 23, sx + 25, sy + 25, TIER[k.tier.ordinal()]);
            if (found) {
                g.item(ClientQuests.shell(k.ordinal()), sx + 5, sy + 4);
            } else {
                g.text(this.font, Component.literal("?"), sx + 10, sy + 8, INK_SOFT, false);
            }
            if (mouseX >= sx && mouseX < sx + 26 && mouseY >= sy && mouseY < sy + 26) {
                hover = k;
                g.fill(sx, sy, sx + 26, sy + 1, GOLD);
                g.fill(sx, sy + 25, sx + 26, sy + 26, GOLD);
                g.fill(sx, sy, sx + 1, sy + 26, GOLD);
                g.fill(sx + 25, sy, sx + 26, sy + 26, GOLD);
            }
            // a tick at the end of a complete row
            if (k.ordinal() % ShellKind.ROW == ShellKind.ROW - 1 && (q.rows() & (1 << k.row())) != 0) {
                g.text(this.font, Component.literal("✔"), sx + 28, sy + 9, GREEN, false);
            }
        }
        int ty = gy + 3 * 30 + 6;
        if (hover != null) {
            boolean found = (q.shells() & hover.bit()) != 0;
            Component name = found ? new ItemStack(hover.item()).getHoverName() : Component.translatable("naufraghi.board.unknown");
            g.text(this.font, name, x, ty, INK, false);
            g.text(this.font, Component.translatable("naufraghi.shell.tier." + hover.tier.name().toLowerCase(java.util.Locale.ROOT)), x, ty + 10,
                    TIER[hover.tier.ordinal()], false);
            this.paragraph(g, Component.translatable("naufraghi.shell.where." + hover.id), x, ty + 22, w, INK_SOFT);
        } else {
            this.paragraph(g, Component.translatable("naufraghi.board.shells.hint"), x, ty, w, INK_SOFT);
        }
    }

    private void missions(GuiGraphicsExtractor g, Net.QuestState q, int x, int y, int w) {
        g.text(this.font, Component.translatable("naufraghi.board.requests"), x, y, INK, false);
        g.fill(x, y + 11, x + w, y + 12, INK_SOFT);
        y += 18;
        Chapters.Chapter c = q.chapter() >= 0 && q.chapter() < Chapters.ALL.size() ? Chapters.ALL.get(q.chapter()) : null;
        if (c == null) {
            y = this.paragraph(g, Component.translatable("naufraghi.chapter.none.text"), x, y, w, INK);
        } else {
            g.text(this.font, Component.translatable("naufraghi.board.chapter", q.chapter() + 1, Chapters.ALL.size()), x, y, INK_SOFT, false);
            y += 10;
            g.text(this.font, Component.translatable("naufraghi.chapter." + c.id() + ".title"), x, y, GOLD, false);
            y += 12;
            y = this.paragraph(g, Component.translatable("naufraghi.chapter." + c.id() + ".text"), x, y, w, INK);
            y += 3;
            g.item(new ItemStack(c.icon()), x, y);
            this.bar(g, x + 22, y + 4, w - 62, q.progress(), c.count(), q.done());
            y += 22;
            if (!c.rewards().isEmpty()) {
                g.text(this.font, Component.translatable("naufraghi.board.reward"), x, y + 4, INK_SOFT, false);
                int rx = x + this.font.width(Component.translatable("naufraghi.board.reward")) + 4;
                for (Chapters.Reward r : c.rewards()) {
                    ItemStack s = r.stack();
                    g.item(s, rx, y);
                    g.itemDecorations(this.font, s, rx, y);
                    rx += 20;
                }
                y += 20;
            }
        }
        y += 2;
        g.fill(x, y, x + w, y + 1, INK_SOFT);
        y += 5;
        g.text(this.font, Component.translatable("naufraghi.board.daily"), x, y, INK, false);
        y += 11;
        Chapters.Daily d = q.daily() >= 0 && q.daily() < Chapters.DAILIES.size() ? Chapters.DAILIES.get(q.daily()) : null;
        if (d == null) {
            y = this.paragraph(g, Component.translatable("naufraghi.daily.none"), x, y, w, INK_SOFT);
        } else {
            y = this.paragraph(g, Component.translatable("naufraghi.daily." + d.id(), d.count()), x, y, w, INK);
            y += 2;
            g.item(new ItemStack(d.icon()), x, y);
            this.bar(g, x + 22, y + 4, w - 62, q.dailyProgress(), d.count(), q.dailyDone());
            y += 20;
        }
        // the group's numbers, at the foot of the page
        int top = (this.height - PAGE_H) / 2 - 12;
        Component stats = Component.translatable("naufraghi.board.stats", q.day(), q.sharks(), q.anacondas(), q.deaths());
        List<FormattedCharSequence> lines = this.font.split(stats, w);
        int sy = top + PAGE_H - 6 - lines.size() * 9;
        for (FormattedCharSequence line : lines) {
            g.text(this.font, line, x, sy, INK_SOFT, false);
            sy += 9;
        }
    }

    private void bar(GuiGraphicsExtractor g, int x, int y, int w, int value, int max, boolean done) {
        g.fill(x, y, x + w, y + 8, INK_SOFT);
        g.fill(x + 1, y + 1, x + w - 1, y + 7, PAPER_DARK);
        int fill = (int) ((w - 2) * Math.min(1.0F, value / (float) Math.max(1, max)));
        if (fill > 0) {
            g.fill(x + 1, y + 1, x + 1 + fill, y + 7, done ? GOLD : GREEN);
        }
        Component label = done ? Component.literal("✔") : Component.literal(Math.min(value, max) + "/" + max);
        g.text(this.font, label, x + w + 4, y, done ? GOLD : INK, false);
    }

    private int paragraph(GuiGraphicsExtractor g, Component text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : this.font.split(text, w)) {
            g.text(this.font, line, x, y, color, false);
            y += 9;
        }
        return y;
    }
}
