package com.poliziotti.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.poliziotti.data.ModData;
import com.poliziotti.item.ModItems;
import com.poliziotti.net.Net;
import com.poliziotti.role.Tier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The choice at the start: two big cards, the 1 € cop (cardboard) and the 1,000,000 € cop (gold),
 * each with all its gadgets. Click one (or press 1 / 2), then confirm. It cannot be closed: the
 * server sends it again until the choice is made.
 */
public class ChooserScreen extends Screen {
    private List<String> poor;
    private List<String> rich;
    private @Nullable Tier selected;
    private boolean waiting;
    private @Nullable Button confirm;
    private int ticks;
    private final List<ItemStack> poorKit = new ArrayList<>();
    private final List<ItemStack> richKit = new ArrayList<>();

    private int cardW;
    private int cardH;
    private int cardY;

    public ChooserScreen(List<String> poor, List<String> rich) {
        super(Component.translatable("poliziotti.chooser.title"));
        this.poor = poor;
        this.rich = rich;
    }

    public void update(List<String> poor, List<String> rich) {
        this.poor = poor;
        this.rich = rich;
        this.waiting = false;
        this.updateButton();
    }

    @Override
    protected void init() {
        this.poorKit.clear();
        this.richKit.clear();
        for (Tier t : Tier.values()) {
            List<ItemStack> out = t.rich() ? this.richKit : this.poorKit;
            for (Item i : ModItems.uniformOf(t)) {
                out.add(new ItemStack(i));
            }
            for (Item i : ModItems.kitOf(t)) {
                out.add(new ItemStack(i));
            }
            out.add(new ItemStack(ModItems.prisonOf(t)));
        }
        this.cardW = Mth.clamp((this.width - 36) / 2, 140, 230);
        this.cardY = 38;
        this.cardH = Mth.clamp(this.height - this.cardY - 40, 130, 220);
        this.confirm = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.confirm())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
        this.updateButton();
    }

    private void updateButton() {
        if (this.confirm == null) {
            return;
        }
        this.confirm.active = this.selected != null && !this.waiting;
        this.confirm.setMessage(this.waiting ? Component.translatable("poliziotti.chooser.waiting")
                : this.selected == null ? Component.translatable("poliziotti.chooser.pick")
                : Component.translatable("poliziotti.chooser.confirm", this.selected.title()));
    }

    private int cardX(Tier t) {
        int gap = 12;
        int total = this.cardW * 2 + gap;
        return (this.width - total) / 2 + (t.rich() ? this.cardW + gap : 0);
    }

    private @Nullable Tier cardAt(double mx, double my) {
        if (my < this.cardY || my >= this.cardY + this.cardH) {
            return null;
        }
        for (Tier t : Tier.values()) {
            int x = this.cardX(t);
            if (mx >= x && mx < x + this.cardW) {
                return t;
            }
        }
        return null;
    }

    private void select(Tier t) {
        if (this.waiting) {
            return;
        }
        this.selected = t;
        this.updateButton();
    }

    private void confirm() {
        if (this.selected == null || this.waiting) {
            return;
        }
        this.waiting = true;
        this.updateButton();
        ClientPlayNetworking.send(new Net.Choose(this.selected.ordinal()));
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
        Tier t = this.cardAt(event.x(), event.y());
        if (t != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.select(t);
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
        if (event.key() == InputConstants.KEY_1) {
            this.select(Tier.POOR);
            return true;
        }
        if (event.key() == InputConstants.KEY_2) {
            this.select(Tier.RICH);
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
        g.fill(0, 0, this.width, this.height, 0xB0000000);
        g.pose().pushMatrix();
        g.pose().translate(this.width / 2.0F, 9.0F);
        g.pose().scale(1.6F, 1.6F);
        g.centeredText(this.font, this.title, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        g.centeredText(this.font, Component.translatable("poliziotti.chooser.subtitle"), this.width / 2, 25, 0xFFB0B0B0);
        Tier hovered = this.cardAt(mouseX, mouseY);
        for (Tier t : Tier.values()) {
            this.card(g, t, t == hovered, a);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void card(GuiGraphicsExtractor g, Tier t, boolean hover, float partial) {
        boolean sel = t == this.selected;
        int x = this.cardX(t);
        int y = this.cardY - (hover || sel ? 3 : 0);
        int w = this.cardW;
        int h = this.cardH;
        float time = this.ticks + partial;
        if (t.rich()) {
            // gold, with a shine passing over it
            g.fill(x - 2, y - 2, x + w + 2, y + h + 2, sel ? 0xFFFFF6C0 : 0xFF8A6A10);
            g.fillGradient(x, y, x + w, y + h, 0xFFF2C230, 0xFF9A6A08);
            int shine = (int) ((time * 3.0F) % (w + 80)) - 40;
            for (int i = 0; i < 18; i++) {
                int sx = x + shine + i - h / 3;
                g.fill(Mth.clamp(sx, x, x + w), y, Mth.clamp(sx + 1, x, x + w), y + h, ARGB.color(40 - Math.abs(i - 9) * 4, 255, 255, 255));
            }
        } else {
            // cardboard with a strip of tape
            g.fill(x - 2, y - 2, x + w + 2, y + h + 2, sel ? 0xFFFFFFFF : 0xFF5A4022);
            g.fillGradient(x, y, x + w, y + h, 0xFFC49A62, 0xFF8E6A3C);
            for (int i = 0; i < h; i += 7) {
                g.fill(x, y + i, x + w, y + i + 1, 0x14000000);
            }
            g.fill(x + w / 2 - 22, y - 3, x + w / 2 + 22, y + 7, 0xC0E8E0C8);
        }
        if (hover && !sel) {
            g.fill(x, y, x + w, y + h, 0x20FFFFFF);
        }
        int ink = t.rich() ? 0xFF3A2400 : 0xFF2E1E0C;
        // the title
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2.0F, y + 12);
        g.pose().scale(1.25F, 1.25F);
        g.centeredText(this.font, t.title().copy().withStyle(s -> s.withBold(true)), 0, 0, t.rich() ? 0xFFFFFFFF : 0xFFFFF4E0);
        g.pose().popMatrix();
        List<FormattedCharSequence> motto = this.font.split(Component.translatable("poliziotti.tier." + t.id() + ".card"), w - 16);
        int ty = y + 28;
        for (FormattedCharSequence line : motto) {
            g.centeredText(this.font, line, x + w / 2, ty, ink);
            ty += 10;
        }
        // the whole kit
        List<ItemStack> kit = t.rich() ? this.richKit : this.poorKit;
        int per = Math.max(1, (w - 12) / 20);
        int rows = (kit.size() + per - 1) / per;
        int gy = Math.max(ty + 4, y + h - 22 - rows * 20);
        for (int i = 0; i < kit.size(); i++) {
            int col = i % per;
            int row = i / per;
            int inRow = Math.min(per, kit.size() - row * per);
            int gx = x + (w - inRow * 20) / 2 + col * 20 + 2;
            float bob = hover ? Mth.sin(time * 0.3F + i) * 1.5F : 0.0F;
            g.fill(gx - 1, gy + row * 20 - 1, gx + 17, gy + row * 20 + 17, 0x30000000);
            g.pose().pushMatrix();
            g.pose().translate(0.0F, bob);
            g.item(kit.get(i), gx, gy + row * 20);
            g.pose().popMatrix();
        }
        // who took it already
        List<String> who = t.rich() ? this.rich : this.poor;
        Component taken = who.isEmpty() ? Component.translatable("poliziotti.chooser.nobody")
                : Component.translatable("poliziotti.chooser.taken", String.join(", ", who));
        g.centeredText(this.font, taken, x + w / 2, y + h - 12, 0xFFFFFFFF);
        g.text(this.font, Component.literal(String.valueOf(t.ordinal() + 1)), x + 4, y + 4, 0x90FFFFFF);
    }
}
