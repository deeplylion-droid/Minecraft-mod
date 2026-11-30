package com.naufraghi.client.pile;

import com.naufraghi.pile.PileRecipe;
import com.naufraghi.pile.Piles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The pile you are looking at (or standing by) tells what it is becoming: the result, what is still
 * missing, what is too much, or that it is about to build itself.
 */
public final class PileHud {
    private PileHud() {
    }

    private static Piles.Pile pile;
    private static PileRecipe.Compare hint;
    private static int seen;

    public static void tick(Minecraft mc) {
        pile = null;
        hint = null;
        if (mc.player == null || mc.level == null) {
            return;
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0F);
        double best = Double.MAX_VALUE;
        for (Piles.Pile p : Piles.find(mc.level, mc.player.getBoundingBox().inflate(6.0, 3.0, 6.0))) {
            if (p.size() < 1) {
                continue;
            }
            Vec3 to = p.centre().subtract(eye);
            double dist = to.length();
            double ang = to.normalize().dot(look);
            if (dist > 5.5 || ang < 0.85 && dist > 2.0) {
                continue;
            }
            double score = dist * (1.5 - ang);
            if (score < best) {
                best = score;
                pile = p;
            }
        }
        if (pile != null) {
            hint = Piles.hint(pile);
            seen++;
        } else {
            seen = 0;
        }
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (hint == null || pile == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) {
            return;
        }
        PileRecipe r = hint.recipe();
        int w = g.guiWidth();
        int h = g.guiHeight();
        int boxW = 190;
        int x = (w - boxW) / 2;
        int y = h - 104;
        boolean ready = hint.matches() && Piles.placeOk(r, pile);
        int a = Math.min(255, seen * 40);
        int boxH = ready ? 38 : 48;
        g.fill(x, y, x + boxW, y + boxH, ARGB.color(a * 160 / 255, 0x101010));
        g.outline(x, y, boxW, boxH, ARGB.color(a, ready ? 0xFFD27A : 0x8A7A5A));
        if (!ready) {
            g.text(mc.font, Component.translatable("naufraghi.pile.crouch"), x + 24, y + 36, ARGB.color(a * 3 / 4, 0x9A9080));
        }
        g.item(r.result().icon(), x + 4, y + 4);
        Component title = Component.translatable("naufraghi.pile.hud", r.name());
        g.text(mc.font, title, x + 24, y + 5, ARGB.color(a, 0xFFF2D6));
        Component line;
        int cx = x + 24;
        if (ready) {
            line = Component.translatable(pile.youngest() < Piles.SETTLE_TICKS ? "naufraghi.pile.ready" : "naufraghi.pile.building");
            g.text(mc.font, line, cx, y + 20, ARGB.color(a, 0x9CE27A));
            return;
        }
        if (!Piles.placeOk(r, pile)) {
            line = Component.translatable(r.where() == PileRecipe.Where.WATER ? "naufraghi.pile.needs_water" : "naufraghi.pile.needs_land");
            g.text(mc.font, line, cx, y + 20, ARGB.color(a, 0xFFB070));
            return;
        }
        if (hint.extra() > 0 && hint.missing() == 0) {
            g.text(mc.font, Component.translatable("naufraghi.pile.too_much"), cx, y + 20, ARGB.color(a, 0xFF8070));
            if (hint.extraItem() != null) {
                g.item(new ItemStack(hint.extraItem()), cx + mc.font.width(Component.translatable("naufraghi.pile.too_much")) + 4, y + 16);
            }
            return;
        }
        g.text(mc.font, Component.translatable("naufraghi.pile.missing"), cx, y + 20, ARGB.color(a, 0xE0D0B0));
        int ix = cx + mc.font.width(Component.translatable("naufraghi.pile.missing")) + 4;
        List<PileRecipe.Part> parts = r.parts();
        for (int i = 0; i < parts.size(); i++) {
            int need = parts.get(i).count() - hint.have()[i];
            if (need <= 0) {
                continue;
            }
            Item item = parts.get(i).items().getFirst();
            g.item(new ItemStack(item), ix, y + 16);
            g.text(mc.font, Component.literal("×" + need), ix + 16, y + 21, ARGB.color(a, 0xFFFFFF));
            ix += 34;
        }
    }
}
