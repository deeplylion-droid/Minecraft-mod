package com.soldi.client.hud;

import com.soldi.ModSounds;
import com.soldi.Soldi;
import com.soldi.client.ClientMatch;
import com.soldi.client.Faces;
import com.soldi.client.Sounds;
import com.soldi.net.Net;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The lottery: a strip of faces that runs under a pointer, slower and slower, and stops on the winner. */
public final class LotteryHud {
    private LotteryHud() {
    }

    private static final Identifier TEX = Soldi.id("textures/gui/lotteria.png");
    private static final int W = 240;
    private static final int H = 56;
    private static final int IN_X = 8;
    private static final int IN_Y = 10;
    private static final int IN_W = 224;
    private static final int IN_H = 36;
    private static final int CELL = 34;
    /** Cells that go by before it stops. */
    private static final int RUN = 46;

    private static Net.Lottery lottery;
    private static long at;
    private static int lastCell;

    public static void receive(Net.Lottery l) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || l.ids().isEmpty()) {
            return;
        }
        lottery = l;
        at = mc.level.getGameTime();
        lastCell = 0;
        Titles.show(Component.literal(l.name().toUpperCase(java.util.Locale.ROOT)), Component.translatable("soldi.title.lottery.prize",
                ClientMatch.euros(l.prize())), "lotteria", 0xFFFFD850, 40);
        Sounds.ui(ModSounds.EVENT, 1.0F, 0.8F);
        Sounds.loop(ModSounds.LOTTERY_ROLL, 0.7F);
    }

    /** The winner is there: the strip stays on him for a moment (see draw), then goes. */
    static void stopped() {
        Sounds.stopLoop();
    }

    public static void reset() {
        lottery = null;
        Sounds.stopLoop();
    }

    /** How many cells have gone by at {@code t} (0-1): fast, then slower and slower. */
    private static float position(float t) {
        float k = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return RUN * (1.0F - k * k * k);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (lottery == null || mc.level == null) {
            Sounds.stopLoop();
            return;
        }
        float age = mc.level.getGameTime() - at;
        if (age >= lottery.ticks()) {
            Sounds.stopLoop();
        }
        if (age > lottery.ticks() + 50 || age < 0.0F) {
            lottery = null;
            return;
        }
        int cell = Mth.floor(position(age / lottery.ticks()) + 0.5F);
        if (cell != lastCell) {
            lastCell = cell;
            Sounds.ui(ModSounds.LOTTERY_TICK, 0.9F + 0.4F * age / lottery.ticks(), 0.8F);
        }
    }

    public static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (lottery == null || mc.level == null) {
            return;
        }
        float age = mc.level.getGameTime() - at + partial;
        float in = Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float out = Mth.clamp((lottery.ticks() + 50 - age) / 10.0F, 0.0F, 1.0F);
        int x = (g.guiWidth() - W) / 2;
        float y = g.guiHeight() * 0.42F + (1.0F - Math.min(in, out)) * 30.0F;
        int white = ARGB.white(Math.min(in, out));
        g.pose().pushMatrix();
        g.pose().translate(0.0F, y);
        boolean blink = ((int) (age / 5.0F)) % 2 == 0;
        g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, 0, 0.0F, blink ? 0.0F : 64.0F, W, H, W, H, 256, 128, white);
        float pos = position(age / lottery.ticks());
        int n = lottery.ids().size();
        g.enableScissor(x + IN_X, IN_Y, x + IN_X + IN_W, IN_Y + IN_H);
        float middle = x + W / 2.0F;
        Font font = mc.font;
        boolean done = age >= lottery.ticks();
        for (int c = Mth.floor(pos) - 5; c <= Mth.floor(pos) + 5; c++) {
            // the last cell is the winner
            int who = Math.floorMod(lottery.winner() + c - RUN, n);
            float cx = middle + (c - pos) * CELL;
            UUID id = lottery.ids().get(who);
            boolean won = done && c == RUN;
            float size = won ? 28.0F + 2.0F * Mth.sin(age * 0.5F) : 24.0F;
            g.pose().pushMatrix();
            g.pose().translate(cx - size / 2.0F, IN_Y + IN_H / 2.0F - size / 2.0F);
            g.pose().scale(size / 24.0F, size / 24.0F);
            if (won) {
                g.fill(-2, -2, 26, 26, 0xFFFFD850);
            }
            Faces.draw(g, id, 0, 0, 24, done && !won ? ARGB.color(255, 0x60, 0x60, 0x60) : -1);
            g.pose().popMatrix();
        }
        g.disableScissor();
        g.blit(RenderPipelines.GUI_TEXTURED, TEX, x + W / 2 - 8, 6, 240.0F, 0.0F, 16, 12, 16, 12, 256, 128, white);
        String prize = ClientMatch.euros(lottery.prize());
        g.centeredText(font, prize, x + W / 2, H + 3, ARGB.color((int) (255 * Math.min(in, out)), 0xFFD850));
        g.pose().popMatrix();
    }
}
