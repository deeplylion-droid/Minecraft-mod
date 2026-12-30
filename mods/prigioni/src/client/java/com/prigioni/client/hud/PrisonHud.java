package com.prigioni.client.hud;

import com.prigioni.client.ClientState;
import com.prigioni.client.cctv.CameraView;
import com.prigioni.data.ModData;
import com.prigioni.data.Role;
import com.prigioni.data.Side;
import com.prigioni.net.Sync;
import com.prigioni.prison.Money;
import com.prigioni.prison.Tier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

/**
 * The scoreboard at the top of the screen: the poor prison on the left, the rich one on the right, "VS" in the
 * middle. Each card: the prison's name and level, its cash (counting up and down to the new value), prisoners on
 * cells, guards, the prisoners' anger, a bar while it is rebuilding, and tags for what is going on (alarm, riot,
 * raid, fire, boss, the bus on its way). Your own prison's card has a golden edge.
 */
public final class PrisonHud {
    private PrisonHud() {
    }

    public static final int CARD_W = 128;
    public static final int CARD_H = 31;
    public static final int GAP = 18;
    public static final int TOP = 3;

    private static final double[] SHOWN = new double[2];
    private static final long[] SEEN = new long[2];
    /** Ticks since the cash last changed (a flash on the number). */
    private static final int[] FLASH = new int[2];
    private static boolean first = true;
    private static long ticks;

    public static void tick(Minecraft mc) {
        ticks++;
        if (!ClientState.known()) {
            first = true;
            return;
        }
        for (Side side : Side.ALL) {
            int i = side.ordinal();
            long cash = ClientState.cash(side);
            if (first) {
                SHOWN[i] = cash;
                SEEN[i] = cash;
            }
            if (cash != SEEN[i]) {
                SEEN[i] = cash;
                FLASH[i] = 0;
            }
            FLASH[i]++;
            double d = cash - SHOWN[i];
            // fast for big jumps, but you still see it counting
            SHOWN[i] += Math.abs(d) < 1.0 ? d : d * 0.18 + Math.signum(d);
        }
        first = false;
    }

    public static void reset() {
        first = true;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientState.built() || mc.gui.hud.isHidden() || CameraView.active()) {
            return;
        }
        Font font = mc.font;
        int mid = g.guiWidth() / 2;
        Role role = ModData.role(mc.player);
        Side mine = role.side();
        card(g, font, Side.POOR, mid - GAP / 2 - CARD_W, TOP, mine == Side.POOR);
        card(g, font, Side.RICH, mid + GAP / 2, TOP, mine == Side.RICH);
        Component vs = Component.literal("VS").withStyle(s -> s.withBold(true));
        g.text(font, vs, mid - font.width(vs) / 2, TOP + CARD_H / 2 - 4, 0xFFFF4040);
    }

    private static void card(GuiGraphicsExtractor g, Font font, Side side, int x, int y, boolean mine) {
        int i = side.ordinal();
        int tier = ClientState.tier(side);
        int flags = ClientState.flags(side);
        boolean alarm = (flags & (Sync.ALARM | Sync.RIOT | Sync.RAID | Sync.FIRE)) != 0;
        boolean blink = alarm && (ticks / 6) % 2 == 0;
        // the card
        int edge = mine ? 0xFFFFD84A : 0xFF3A3A3A;
        if (blink) {
            edge = 0xFFFF3030;
        }
        g.fill(x - 1, y - 1, x + CARD_W + 1, y + CARD_H + 1, edge);
        g.fill(x, y, x + CARD_W, y + CARD_H, 0xC0101010);
        g.fill(x, y, x + 3, y + CARD_H, 0xFF000000 | side.colour);
        // name and level
        icon(g, side == Side.RICH ? "rich" : "poor", x + 5, y + 2, 9);
        MutableComponent name = Component.translatable("prigioni.side." + side.id() + ".short").withStyle(s -> s.withBold(true));
        g.text(font, name, x + 16, y + 3, 0xFF000000 | side.colour);
        Component lvl = Component.translatable("prigioni.hud.level", tier, Tier.of(tier).title());
        int lw = font.width(lvl);
        g.pose().pushMatrix();
        g.pose().translate(x + CARD_W - 3 - lw * 0.75F, y + 4);
        g.pose().scale(0.75F, 0.75F);
        g.text(font, lvl, 0, 0, 0xFFC8C8C8);
        g.pose().popMatrix();
        // the cash, big
        long shown = Math.round(SHOWN[i]);
        int cashColour = FLASH[i] < 10 && (FLASH[i] / 2) % 2 == 0 ? 0xFFFFFFFF : 0xFF7CFF6A;
        if (ClientState.cash(side) < SHOWN[i] - 0.5) {
            cashColour = 0xFFFF7060;
        }
        Component cash = Component.literal(Money.format(shown));
        Component cells = Component.translatable("prigioni.hud.cells", ClientState.prisoners(side), ClientState.capacity(side) + ClientState.supers(side));
        icon(g, "cash", x + 5, y + 13, 10);
        // (a million does not fit that big beside the cells)
        float room = CARD_W - 12 - font.width(cells) * 0.75F - 18.0F;
        float big = Math.min(1.25F, room / Math.max(1, font.width(cash)));
        g.pose().pushMatrix();
        g.pose().translate(x + 17, y + 14 + (1.25F - big) * 4.0F);
        g.pose().scale(big, big);
        g.text(font, cash, 0, 0, cashColour);
        g.pose().popMatrix();
        // prisoners and guards, small, at the right
        Component guards = Component.translatable("prigioni.hud.guards", ClientState.guards(side));
        g.pose().pushMatrix();
        g.pose().translate(x + CARD_W - 3 - font.width(cells) * 0.75F, y + 13);
        g.pose().scale(0.75F, 0.75F);
        g.text(font, cells, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        icon(g, "cell", x + CARD_W - 12 - (int) (font.width(cells) * 0.75F), y + 12, 8);
        g.pose().pushMatrix();
        g.pose().translate(x + CARD_W - 3 - font.width(guards) * 0.75F, y + 20);
        g.pose().scale(0.75F, 0.75F);
        g.text(font, guards, 0, 0, 0xFF9FC8FF);
        g.pose().popMatrix();
        // the anger of the prisoners: a thin bar along the bottom, red when it is near a riot
        int anger = Mth.clamp(ClientState.anger(side), 0, 100);
        int bx = x + 6;
        int bw = CARD_W - 12;
        g.fill(bx, y + CARD_H - 4, bx + bw, y + CARD_H - 2, 0xFF303030);
        int angerColour = anger >= 80 ? ((ticks / 4) % 2 == 0 ? 0xFFFF2020 : 0xFFFF8080) : anger >= 50 ? 0xFFFF9020 : 0xFFE0C040;
        g.fill(bx, y + CARD_H - 4, bx + bw * anger / 100, y + CARD_H - 2, angerColour);
        // under the card: building bar, then the tags
        int ty = y + CARD_H + 3;
        float progress = ClientState.progress(side);
        if (progress >= 0.0F) {
            Component b = Component.translatable("prigioni.hud.building", Math.round(progress * 100.0F));
            g.fill(x, ty, x + CARD_W, ty + 10, 0xC0101010);
            g.fill(x, ty, x + (int) (CARD_W * Mth.clamp(progress, 0.0F, 1.0F)), ty + 10, 0xC000A0FF);
            g.text(font, b, x + CARD_W / 2 - font.width(b) / 2, ty + 1, 0xFFFFFFFF);
            ty += 12;
        }
        int tx = x;
        tx = tag(g, font, tx, ty, flags, Sync.RIOT, "riot", 0xFFFF3030, true);
        tx = tag(g, font, tx, ty, flags, Sync.RAID, "raid", 0xFFB040FF, true);
        tx = tag(g, font, tx, ty, flags, Sync.FIRE, "fire", 0xFFFF8020, true);
        tx = tag(g, font, tx, ty, flags, Sync.ALARM, "alarm", 0xFFFF5050, true);
        tx = tag(g, font, tx, ty, flags, Sync.BOSS, "boss", 0xFFFFD84A, false);
        tx = tag(g, font, tx, ty, flags, Sync.RUINED, "ruined", 0xFF909090, false);
        int eta = ClientState.eta(side);
        if (eta >= 0) {
            int sec = (eta + 19) / 20;
            Component bus = Component.translatable("prigioni.hud.bus", sec / 60, String.format("%02d", sec % 60));
            pill(g, font, tx, ty, bus, 0xFFFFC020);
        }
    }

    private static int tag(GuiGraphicsExtractor g, Font font, int x, int y, int flags, int flag, String key, int colour, boolean flashing) {
        if ((flags & flag) == 0) {
            return x;
        }
        if (flashing && (ticks / 8) % 2 == 1) {
            colour = 0xFFFFFFFF;
        }
        return pill(g, font, x, y, Component.translatable("prigioni.hud.tag." + key), colour, ICONS.contains(key) ? key : null);
    }

    /** The tags that have their own little picture (textures/gui/hud/<name>.png, 16 x 16). */
    private static final java.util.Set<String> ICONS = java.util.Set.of("riot", "raid", "fire", "alarm");

    private static void icon(GuiGraphicsExtractor g, String name, int x, int y, int size) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, com.prigioni.Prigioni.id("textures/gui/hud/" + name + ".png"), x, y, 0.0F, 0.0F,
                size, size, 16, 16, 16, 16);
    }

    private static int pill(GuiGraphicsExtractor g, Font font, int x, int y, Component text, int colour) {
        return pill(g, font, x, y, text, colour, null);
    }

    private static int pill(GuiGraphicsExtractor g, Font font, int x, int y, Component text, int colour, String picture) {
        int pad = picture == null ? 0 : 9;
        int w = (int) (font.width(text) * 0.75F) + 6 + pad;
        g.fill(x, y, x + w, y + 9, 0xD0101010);
        g.fill(x, y + 8, x + w, y + 9, colour);
        if (picture != null) {
            icon(g, picture, x + 2, y, 8);
        }
        g.pose().pushMatrix();
        g.pose().translate(x + 3 + pad, y + 1.5F);
        g.pose().scale(0.75F, 0.75F);
        g.text(font, text, 0, 0, colour);
        g.pose().popMatrix();
        return x + w + 2;
    }
}
