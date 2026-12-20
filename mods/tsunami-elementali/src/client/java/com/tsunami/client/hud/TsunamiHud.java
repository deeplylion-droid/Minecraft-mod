package com.tsunami.client.hud;

import com.tsunami.Tsunami;
import com.tsunami.client.ClientGame;
import com.tsunami.client.fx.Submersion;
import com.tsunami.data.ModData;
import com.tsunami.element.Element;
import com.tsunami.game.Phase;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import com.tsunami.item.ModItems;
import com.tsunami.power.Power;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * What the screen shows: the team's essences (top left, with "+N" when you pick some up), where the game
 * is and how long is left (top middle: the countdown to the titan, the impact, the flood, the monsters
 * left), the dome's strength, the power of the gauntlet and its cooldown, the red of the alarm, and the
 * colour of the element when you are in it.
 */
public final class TsunamiHud {
    private TsunamiHud() {
    }

    private static final int POPUP_TICKS = 40;
    private static final long[] gainAt = new long[Element.ALL.length];
    private static final int[] gain = new int[Element.ALL.length];

    /** The essence just picked up (shown next to its icon). */
    public static void essence(Element e, int amount) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        int i = e.ordinal();
        gain[i] = now - gainAt[i] < POPUP_TICKS ? gain[i] + amount : amount;
        gainAt[i] = now;
    }

    public static void reset() {
        java.util.Arrays.fill(gainAt, 0L);
        java.util.Arrays.fill(gain, 0);
    }

    /** Under the rest of the HUD: the element's colour when the camera is in it. */
    public static void tint(GuiGraphicsExtractor g, DeltaTracker delta) {
        float k = Submersion.amount(delta.getGameTimeDeltaPartialTick(false));
        if (k <= 0.01F) {
            return;
        }
        Element e = Submersion.element();
        float strength = switch (e) {
            case ACQUA -> 0.28F;
            case LAVA -> 0.55F;
            case ACIDO -> 0.38F;
            case NATURA -> 0.42F;
            case VUOTO -> 0.6F;
            case TEMPESTA -> 0.5F;
            case SABBIA -> 0.62F;
            case ORO -> 0.58F;
            case GLITCH -> 0.55F;
        };
        int c = e.fogColour;
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), ARGB.color((int) (255 * strength * k), (c >> 16) & 255, (c >> 8) & 255, c & 255));
    }

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gui.hud.isHidden() || !ClientGame.inOverworld()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float now = mc.level.getGameTime() + partial;
        WaveState w = ClientGame.wave;
        Font font = mc.font;
        alarm(g, w, now);
        bank(g, font, now);
        banner(g, font, w, now);
        gauntlet(g, font, player, now);
    }

    // ------------------------------------------------------------------ the essences

    private static final int BANK_PER_ROW = 5;
    private static final int BANK_CELL = 38;
    private static final int BANK_ROW = 11;

    private static void bank(GuiGraphicsExtractor g, Font font, float now) {
        if (ClientGame.phase() == Phase.IDLE && !ClientGame.wave.hasBunker()) {
            return;
        }
        // two rows of five, so the row never runs into the banner in the middle
        int rows = (Element.ALL.length + BANK_PER_ROW - 1) / BANK_PER_ROW;
        g.fill(2, 2, 4 + BANK_PER_ROW * BANK_CELL + 1, 4 + rows * BANK_ROW - 1, 0x70000000);
        for (Element e : Element.ALL) {
            int i = e.ordinal();
            int x = 4 + (i % BANK_PER_ROW) * BANK_CELL;
            int y = 4 + (i / BANK_PER_ROW) * BANK_ROW;
            int n = ClientGame.team.bank(i);
            // the icon in its font, the number in the normal one (a child would inherit the icon font: boxes)
            MutableComponent c = Component.empty().append(Component.literal(e.glyph()).withStyle(e.fontStyle()))
                    .append(Component.literal(" " + n).withStyle(Style.EMPTY.withColor(0xFFFFFF)));
            g.text(font, c, x, y, 0xFFFFFFFF);
            float age = now - gainAt[i];
            if (gainAt[i] > 0 && age >= 0.0F && age < POPUP_TICKS) {
                float k = age / POPUP_TICKS;
                int a = (int) (255 * (1.0F - k * k));
                if (a > 8) {
                    // "+N" next to the number, rising a little while it fades
                    g.text(font, Component.literal("+" + gain[i]), x + font.width(c) + 2, y - (int) (k * 3.0F),
                            ARGB.color(a, (e.colour >> 16) & 255, (e.colour >> 8) & 255, e.colour & 255));
                }
            }
        }
    }

    // ------------------------------------------------------------------ the phase and the dome

    private static void banner(GuiGraphicsExtractor g, Font font, WaveState w, float now) {
        Phase phase = w.phaseEnum();
        Element e = Element.byIndex(w.element());
        int mid = g.guiWidth() / 2;
        int y = 4;
        Component line = switch (phase) {
            case IDLE -> null;
            case CALM -> e == null ? null : Component.translatable("hud.tsunami.calm", e.title(), clock(w.phaseEnd() - now));
            case TITAN -> e == null ? null : Component.translatable("hud.tsunami.titan", e.title());
            case WAVE -> {
                if (e == null) {
                    yield null;
                }
                float left = impactIn(w, now);
                yield left > 0.0F ? Component.translatable("hud.tsunami.wave", e.title(), clock(left))
                        : Component.translatable("hud.tsunami.wave_hit", e.title());
            }
            case FLOOD -> e == null ? null : Component.translatable("hud.tsunami.flood", e.title(), clock(w.phaseEnd() - now));
            case RECEDE -> Component.translatable("hud.tsunami.recede");
            case SIEGE -> Component.translatable("hud.tsunami.siege", ClientGame.team.alive());
            case BOSS -> null;
            case VICTORY -> Component.translatable("hud.tsunami.victory");
        };
        if (line != null) {
            int colour = 0xFFFFFFFF;
            if (phase == Phase.TITAN || phase == Phase.WAVE && impactIn(w, now) < 10.0F * 20.0F) {
                // urgent: it pulses
                float p = 0.5F + 0.5F * Mth.sin(now * 0.35F);
                colour = ARGB.color(255, 255, (int) (120 + 135 * p), (int) (120 + 135 * p));
            }
            int width = font.width(line);
            g.fill(mid - width / 2 - 4, y - 2, mid + width / 2 + 4, y + 10, 0x80000000);
            g.centeredText(font, line, mid, y, colour);
            y += 14;
        }
        boolean danger = phase == Phase.TITAN || phase.flooded();
        if (w.hasBunker() && danger) {
            dome(g, font, w, mid, y, now);
        }
    }

    private static void dome(GuiGraphicsExtractor g, Font font, WaveState w, int mid, int y, float now) {
        int width = 120;
        int x0 = mid - width / 2;
        float integrity = Mth.clamp(w.integrity(), 0.0F, 1.0F);
        boolean broken = w.breachStart() > 0L;
        g.fill(x0 - 13, y - 2, x0 + width + 30, y + 9, 0x80000000);
        g.text(font, Element.icon(5), x0 - 11, y - 1, 0xFFFFFFFF);
        g.fill(x0, y + 1, x0 + width, y + 6, 0xFF202020);
        int fill = (int) (width * integrity);
        int col;
        if (integrity > 0.6F) {
            col = 0xFF4FE06A;
        } else if (integrity > 0.3F) {
            col = 0xFFF0C43A;
        } else {
            col = 0xFFE5482E;
        }
        if (broken) {
            float p = 0.5F + 0.5F * Mth.sin(now * 0.5F);
            col = ARGB.color(255, 255, (int) (40 + 60 * p), (int) (40 + 60 * p));
            fill = width;
        }
        g.fill(x0, y + 1, x0 + fill, y + 6, col);
        if (w.has(WaveState.SHIELD) && !broken) {
            // the energy shield: a cyan line over the bar
            g.fill(x0, y, x0 + width, y + 1, 0xFF7FF8FF);
        }
        Component label = broken ? Component.translatable("hud.tsunami.breached") : Component.literal(Math.round(integrity * 100) + "%");
        g.text(font, label, x0 + width + 4, y - 1, broken ? 0xFFFF6040 : 0xFFFFFFFF);
    }

    /** Ticks until the front reaches the dome (negative once it has). */
    private static float impactIn(WaveState w, float now) {
        if (w.waveStart() == 0L || w.speed() <= 0.0F) {
            return -1.0F;
        }
        double dist = WaveMath.along(w, w.cx() + 0.5, w.cz() + 0.5) - w.domeR();
        return (float) (w.waveStart() + dist / w.speed() - now);
    }

    private static String clock(float ticks) {
        int s = Math.max(0, Mth.ceil(ticks / 20.0F));
        return s >= 60 ? (s / 60) + ":" + String.format("%02d", s % 60) : s + "s";
    }

    // ------------------------------------------------------------------ the alarm

    private static void alarm(GuiGraphicsExtractor g, WaveState w, float now) {
        Phase p = w.phaseEnum();
        if (!w.has(WaveState.ALARM) || p != Phase.TITAN && p != Phase.WAVE) {
            return;
        }
        float pulse = Math.max(0.0F, Mth.sin(now * 0.4F));
        int a = (int) (90 * pulse);
        if (a < 4) {
            return;
        }
        int W = g.guiWidth();
        int H = g.guiHeight();
        for (int i = 0; i < 6; i++) {
            int c = ARGB.color(a * (6 - i) / 6, 255, 20, 20);
            g.fill(i, i, W - i, i + 1, c);
            g.fill(i, H - i - 1, W - i, H - i, c);
            g.fill(i, i + 1, i + 1, H - i - 1, c);
            g.fill(W - i - 1, i + 1, W - i, H - i - 1, c);
        }
    }

    // ------------------------------------------------------------------ the gauntlet

    private static void gauntlet(GuiGraphicsExtractor g, Font font, LocalPlayer player, float now) {
        boolean holding = player.getMainHandItem().is(ModItems.GUANTO_ELEMENTALE) || player.getOffhandItem().is(ModItems.GUANTO_ELEMENTALE);
        if (!holding) {
            return;
        }
        Integer chosen = player.getAttached(ModData.POWER);
        Power power = chosen == null ? null : Power.byIndex(chosen);
        int W = g.guiWidth();
        int H = g.guiHeight();
        int x = W / 2 + 96;
        int y = H - 24;
        if (power == null) {
            g.text(font, Component.translatable("hud.tsunami.no_power"), x, y + 6, 0xFFC0C0C0);
            return;
        }
        Identifier icon = Tsunami.id("textures/gui/power/" + power.id + ".png");
        g.fill(x - 1, y - 1, x + 23, y + 23, 0xA0000000);
        g.blit(RenderPipelines.GUI_TEXTURED, icon, x, y, 0, 0, 22, 22, 32, 32, 32, 32, 0xFFFFFFFF);
        Long until = player.getAttached(ModData.COOLDOWN);
        float left = until == null ? 0.0F : until - now;
        if (left > 0.0F) {
            float k = Mth.clamp(left / power.cooldown, 0.0F, 1.0F);
            // the icon darkens from the top as it cools down
            g.fill(x, y, x + 22, y + (int) (22 * k), 0xB0000000);
            int bx = W / 2 - 20;
            int by = H / 2 + 9;
            g.fill(bx, by, bx + 40, by + 2, 0x90000000);
            g.fill(bx, by, bx + (int) (40 * (1.0F - k)), by + 2, ARGB.color(230, (power.element.colour >> 16) & 255, (power.element.colour >> 8) & 255,
                    power.element.colour & 255));
        }
        g.text(font, power.title(), x + 26, y + 7, 0xFFFFFFFF);
    }
}
