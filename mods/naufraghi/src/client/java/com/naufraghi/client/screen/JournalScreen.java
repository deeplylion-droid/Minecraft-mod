package com.naufraghi.client.screen;

import com.naufraghi.client.quest.ClientQuests;
import com.naufraghi.pile.PileRecipe;
import com.naufraghi.pile.PileRecipes;
import com.naufraghi.quest.Stories;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The castaway's journal: an open book. The first pages tell how to survive; then the stories Tobia
 * has told round the fire so far; then one page for every thing you can build by throwing its pieces
 * in a pile, with the pieces, the count and where (on land, in the sea).
 */
public class JournalScreen extends Screen {
    private static final int PAGE_W = 150;
    private static final int PAGE_H = 186;
    private static final int PAPER = 0xFFE9D9B4;
    private static final int PAPER_DARK = 0xFFD8C49A;
    private static final int INK = 0xFF3B2A1A;
    private static final int INK_SOFT = 0xFF6E5638;
    private static final String[] TIPS = {"intro", "tobia", "shells", "thirst", "sun", "coconut", "camp", "raft", "shark", "anaconda", "weapons",
            "sea", "whale", "turtles", "seabed", "monkeys", "monkey_friend", "storm", "race", "volley", "night", "graves", "rescue", "stories"};
    /** Rows of a story on its first page (under the title) and on the following ones. */
    private static final int STORY_ROWS_FIRST = 14;
    private static final int STORY_ROWS = 17;
    /** Rows of advice on a page, under its title. */
    private static final int TIP_ROWS = 14;

    private int spread;
    private Button prev;
    private Button next;

    public JournalScreen() {
        super(Component.translatable("item.naufraghi.journal"));
    }

    // the told stories, laid out in pages: the rows of each page, its story and whether it is the story's first or last page
    private final List<List<FormattedCharSequence>> storyRows = new ArrayList<>();
    private final List<Integer> storyOf = new ArrayList<>();
    private final List<Boolean> storyFirst = new ArrayList<>();
    private final List<Boolean> storyLast = new ArrayList<>();
    private int storiesLaidOut = -1;

    private void layoutStories() {
        int told = Math.max(0, Math.min(ClientQuests.state.stories(), Stories.COUNT));
        if (told == this.storiesLaidOut) {
            return;
        }
        this.storiesLaidOut = told;
        this.storyRows.clear();
        this.storyOf.clear();
        this.storyFirst.clear();
        this.storyLast.clear();
        int w = PAGE_W - 22;
        for (int story = 0; story < told; story++) {
            List<FormattedCharSequence> rows = new ArrayList<>();
            for (int line = 0; line < Stories.LINES; line++) {
                rows.addAll(this.font.split(Component.translatable(Stories.line(story, line)), w));
            }
            int at = 0;
            while (at < rows.size()) {
                int end = Math.min(rows.size(), at + (at == 0 ? STORY_ROWS_FIRST : STORY_ROWS));
                this.storyRows.add(new ArrayList<>(rows.subList(at, end)));
                this.storyOf.add(story);
                this.storyFirst.add(at == 0);
                this.storyLast.add(end == rows.size());
                at = end;
            }
        }
    }

    // the advice, laid out in pages too: a long one goes on over the next page
    private final List<List<FormattedCharSequence>> tipRows = new ArrayList<>();
    private final List<Integer> tipOf = new ArrayList<>();
    private final List<Boolean> tipFirst = new ArrayList<>();
    private final List<Boolean> tipLast = new ArrayList<>();

    private void layoutTips() {
        if (!this.tipRows.isEmpty()) {
            return;
        }
        int w = PAGE_W - 22;
        for (int tip = 0; tip < TIPS.length; tip++) {
            List<FormattedCharSequence> rows = this.font.split(Component.translatable("naufraghi.journal." + TIPS[tip]), w);
            int at = 0;
            do {
                int end = Math.min(rows.size(), at + TIP_ROWS);
                this.tipRows.add(new ArrayList<>(rows.subList(at, end)));
                this.tipOf.add(tip);
                this.tipFirst.add(at == 0);
                this.tipLast.add(end == rows.size());
                at = end;
            } while (at < rows.size());
        }
    }

    private int pages() {
        this.layoutTips();
        this.layoutStories();
        return this.tipRows.size() + this.storyRows.size() + PileRecipes.ALL.size();
    }

    private int spreads() {
        return (this.pages() + 1) / 2;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = (this.height + PAGE_H) / 2 + 4;
        this.prev = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> this.turn(-1)).bounds(cx - PAGE_W, y, 24, 20).build());
        this.next = this.addRenderableWidget(Button.builder(Component.literal(">"), b -> this.turn(1)).bounds(cx + PAGE_W - 24, y, 24, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(cx - 40, y, 80, 20).build());
        this.update();
    }

    private void turn(int d) {
        this.spread = Math.max(0, Math.min(this.spreads() - 1, this.spread + d));
        this.update();
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.0F);
        }
    }

    private void update() {
        if (this.prev != null) {
            this.prev.active = this.spread > 0;
            this.next.active = this.spread < this.spreads() - 1;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT || key == com.mojang.blaze3d.platform.InputConstants.KEY_A) {
            this.turn(-1);
            return true;
        }
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT || key == com.mojang.blaze3d.platform.InputConstants.KEY_D) {
            this.turn(1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        this.turn(scrollY > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int cx = this.width / 2;
        int top = (this.height - PAGE_H) / 2 - 8;
        // cover, then the two pages and the spine
        g.fill(cx - PAGE_W - 8, top - 6, cx + PAGE_W + 8, top + PAGE_H + 6, 0xFF5A3A22);
        g.fill(cx - PAGE_W - 6, top - 4, cx + PAGE_W + 6, top + PAGE_H + 4, 0xFF7A5232);
        g.fill(cx - PAGE_W, top, cx - 1, top + PAGE_H, PAPER);
        g.fill(cx + 1, top, cx + PAGE_W, top + PAGE_H, PAPER);
        g.fill(cx - 5, top, cx - 1, top + PAGE_H, PAPER_DARK);
        g.fill(cx + 1, top, cx + 5, top + PAGE_H, PAPER_DARK);
        g.fill(cx - 1, top, cx + 1, top + PAGE_H, 0xFF8A6A44);
        // water stains
        g.fill(cx - PAGE_W + 12, top + PAGE_H - 30, cx - PAGE_W + 40, top + PAGE_H - 22, 0x1A6A5030);
        g.fill(cx + PAGE_W - 50, top + 10, cx + PAGE_W - 30, top + 22, 0x146A5030);
        for (int side = 0; side < 2; side++) {
            int page = this.spread * 2 + side;
            int x = side == 0 ? cx - PAGE_W + 10 : cx + 12;
            if (page < this.pages()) {
                this.page(g, page, x, top + 10, PAGE_W - 22);
                Component num = Component.literal(String.valueOf(page + 1));
                g.text(this.font, num, side == 0 ? x : x + PAGE_W - 26 - this.font.width(num), top + PAGE_H - 12, INK_SOFT, false);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void page(GuiGraphicsExtractor g, int page, int x, int y, int w) {
        this.layoutTips();
        if (page < this.tipRows.size()) {
            String id = TIPS[this.tipOf.get(page)];
            // the title again, paler, on the pages where the advice goes on
            g.text(this.font, Component.translatable("naufraghi.journal." + id + ".title"), x, y, this.tipFirst.get(page) ? INK : INK_SOFT, false);
            y += 14;
            for (FormattedCharSequence row : this.tipRows.get(page)) {
                g.text(this.font, row, x, y, INK, false);
                y += 10;
            }
            if (id.equals("stories") && this.tipLast.get(page)) {
                g.text(this.font, Component.translatable("naufraghi.journal.stories.count", Math.min(ClientQuests.state.stories(), Stories.COUNT),
                        Stories.COUNT), x, y + 6, INK_SOFT, false);
            }
            return;
        }
        page -= this.tipRows.size();
        if (page < this.storyRows.size()) {
            int story = this.storyOf.get(page);
            if (this.storyFirst.get(page)) {
                g.text(this.font, Component.translatable("naufraghi.journal.stories.title"), x, y, INK_SOFT, false);
                g.text(this.font, Component.translatable(Stories.title(story)), x, y + 11, INK, false);
                g.fill(x, y + 22, x + w, y + 23, INK_SOFT);
                y += 27;
            }
            for (FormattedCharSequence row : this.storyRows.get(page)) {
                g.text(this.font, row, x, y, INK, false);
                y += 9;
            }
            if (this.storyLast.get(page) && y + 14 < (this.height - PAGE_H) / 2 - 8 + PAGE_H - 14) {
                Component by = Component.translatable("naufraghi.journal.story.by");
                g.text(this.font, by, x + w - this.font.width(by), y + 5, INK_SOFT, false);
            }
            return;
        }
        PileRecipe r = PileRecipes.ALL.get(page - this.storyRows.size());
        // big icon, name
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(2.0F, 2.0F);
        g.item(r.result().icon(), 0, 0);
        g.pose().popMatrix();
        int tx = x + 38;
        List<FormattedCharSequence> title = this.font.split(r.name(), w - 38);
        int ty = y + (title.size() > 1 ? 4 : 10);
        for (FormattedCharSequence line : title) {
            g.text(this.font, line, tx, ty, INK, false);
            ty += 10;
        }
        y += 38;
        Component where = Component.translatable(switch (r.where()) {
            case LAND -> "naufraghi.journal.throw_land";
            case WATER -> "naufraghi.journal.throw_water";
            case ANY -> "naufraghi.journal.throw_any";
        });
        g.text(this.font, where, x, y, INK_SOFT, false);
        y += 12;
        // the pieces: icon, count, name
        for (PileRecipe.Part part : r.parts()) {
            ItemStack shown = part.display();
            g.item(shown, x, y);
            String count = "×" + part.count();
            g.text(this.font, count, x + 18, y + 4, INK, false);
            Component name = part.items().size() > 1 ? Component.translatable("naufraghi.journal.or", shown.getHoverName(),
                    new ItemStack(part.items().get(1)).getHoverName()) : shown.getHoverName();
            List<FormattedCharSequence> lines = this.font.split(name, w - 40);
            int ly = y + (lines.size() > 1 ? 0 : 4);
            for (FormattedCharSequence line : lines) {
                g.text(this.font, line, x + 36, ly, INK_SOFT, false);
                ly += 9;
            }
            y += Math.max(19, lines.size() * 9 + 3);
        }
        y += 4;
        this.paragraph(g, Component.translatable("naufraghi.pile." + r.id() + ".desc"), x, y, w);
    }

    private int paragraph(GuiGraphicsExtractor g, Component text, int x, int y, int w) {
        List<FormattedCharSequence> lines = new ArrayList<>(this.font.split(text, w));
        for (FormattedCharSequence line : lines) {
            g.text(this.font, line, x, y, INK, false);
            y += 10;
        }
        return y;
    }
}
