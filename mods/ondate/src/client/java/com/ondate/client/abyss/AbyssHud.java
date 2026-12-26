package com.ondate.client.abyss;

import com.ondate.Ondate;
import com.ondate.abyss.AbyssPhase;
import com.ondate.client.ClientGame;
import com.ondate.client.hud.OndateHud;
import com.ondate.net.Net;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The instruments of the house: on the right the depth gauge, a slice of the sea with the stops and the little house that
 * goes down, and the number of metres; at the top left the air and what is wrong with the house (cracks, holes, monsters);
 * at the top the stop, how long it lasts, who is alive. Drawn also with F1.
 */
public final class AbyssHud {
    private AbyssHud() {
    }

    private static final Identifier SCALE = gui("scala");
    private static final Identifier PLATE = gui("quadrante");
    private static final Identifier HOUSE = gui("casetta");
    private static final Identifier HOUSE_BAD = gui("casetta_crepa");
    private static final Identifier STOP = gui("tappa");
    private static final Identifier AIR = gui("barra_aria");
    private static final Identifier CRACK = gui("crepa");
    private static final Identifier HOLE = gui("falla");
    private static final Identifier CLOSED = gui("chiusa");
    private static final Identifier OPEN = gui("aperta");
    private static final Identifier PRESSURE = gui("pressione");
    private static final Identifier DARK = gui("buio");
    private static final Identifier MONSTER = gui("mostro");
    private static final Identifier BOTTOM = gui("fondo");
    private static final Identifier PLAYER = Ondate.id("textures/gui/hud/giocatore.png");
    private static final Identifier CLOCK = Ondate.id("textures/gui/hud/orologio.png");
    private static final Identifier HAMMER = Ondate.id("textures/gui/hud/martello.png");
    private static final Identifier BOSS = Ondate.id("textures/gui/hud/boss.png");

    private static final int CYAN = 0xFF7FE9FF;
    private static final int RED = 0xFFFF5A4A;
    private static final int ORANGE = 0xFFFFB347;

    /** The tube inside the gauge's texture. */
    private static final int TUBE_X = 11;
    private static final int TUBE_Y = 14;
    private static final int TUBE_H = 148;

    /** The air as it is drawn: it runs after the real one. */
    private static float shownAir = 1.0F;

    /** A flash at the edges of the screen (something cracked, something gave way). */
    private static int flashColour;
    private static int flashTicks = 1;
    private static float flashLeft;

    static void flash(int colour, int ticks) {
        flashColour = colour;
        flashTicks = ticks;
        flashLeft = ticks;
    }

    static void tick() {
        flashLeft = Math.max(0.0F, flashLeft - 1.0F);
    }

    private static Identifier gui(String name) {
        return Ondate.id("textures/gui/abisso/" + name + ".png");
    }

    public static void draw(GuiGraphicsExtractor g, Font font, float partial, float now) {
        Net.AbyssState s = AbyssClient.state();
        if (s == null) {
            return;
        }
        AbyssPhase phase = AbyssClient.phase();
        if (flashLeft > 0.0F) {
            float k = (flashLeft - partial) / flashTicks;
            OndateHud.edges(g, (flashColour & 0x00FFFFFF) | (int) ((flashColour >>> 24) * Mth.clamp(k, 0.0F, 1.0F)) << 24, 34);
        }
        int bars = OndateHud.bossBars(g);
        head(g, font, s, phase, partial, now, bars > 0 ? 22 + 19 * (Math.min(bars, 4) - 1) : 3);
        if (phase.deep()) {
            gauge(g, font, s, phase, partial, now);
            if (phase.under()) {
                state(g, font, s, partial, now);
                airWarning(g, font, s, partial, now);
            }
        }
        if (phase == AbyssPhase.BUILD || phase == AbyssPhase.SIREN) {
            count(g, font, phase, partial, now);
        }
        if (AbyssClient.paused()) {
            OndateHud.paused(g, font, now);
        }
    }

    // ------------------------------------------------------------------ the depth

    private static void gauge(GuiGraphicsExtractor g, Font font, Net.AbyssState s, AbyssPhase phase, float partial, float now) {
        int W = g.guiWidth();
        int H = g.guiHeight();
        float depth = AbyssClient.depth(partial);
        // the plate with the metres
        int px = W - 104 - 5;
        int py = 5;
        g.blit(RenderPipelines.GUI_TEXTURED, PLATE, px, py, 0.0F, 0.0F, 104, 30, 104, 30);
        String text = metres(depth);
        float fit = Math.min(2.0F, 88.0F / Math.max(1, font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(px + 52.0F, py + 15.5F);
        g.pose().scale(fit, fit);
        boolean moving = phase == AbyssPhase.DIVE && !AbyssClient.paused();
        g.centeredText(font, text, 0, -4, moving ? 0xFFFFFFFF : CYAN);
        g.pose().popMatrix();
        // how much it weighs on the glass: an atmosphere more every ten metres
        String atm = String.format(Locale.ITALIAN, "%,d atm", 1 + Math.round(depth / 10.0F));
        int aw = font.width(atm) + 23;
        line(g, font, PRESSURE, atm, px - aw - 3, py + 6, depth >= 4000.0F ? RED : depth >= 1000.0F ? ORANGE : 0xFFFFFFFF);
        // the gauge under it
        int room = H - 40 - 6;
        float k = Math.min(1.0F, room / 176.0F);
        g.pose().pushMatrix();
        g.pose().translate(W - 5 - 32 * k, 38.0F);
        g.pose().scale(k, k);
        g.blit(RenderPipelines.GUI_TEXTURED, SCALE, 0, 0, 0.0F, 0.0F, 32, 176, 32, 176);
        List<String> names = s.names();
        int n = names.size();
        for (int i = 0; i < n; i++) {
            int y = Math.round(at(i + 1, n)) - 3;
            boolean done = i < s.stop() || i == s.stop() && phase != AbyssPhase.DIVE;
            boolean next = i == s.stop() && phase == AbyssPhase.DIVE;
            int frame = done ? 2 : next ? 1 : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, STOP, TUBE_X - 9, y, frame * 7.0F, 0.0F, 7, 7, 21, 7);
            // the name of the stop where it is going (or is), at the left of the gauge
            if (i == s.stop() && phase != AbyssPhase.DEFEAT) {
                Component label = Component.literal(names.get(i));
                int w = font.width(label);
                int c = next ? ((int) (now / 8.0F)) % 2 == 0 ? 0xFFFFFFFF : CYAN : CYAN;
                g.fill(TUBE_X - 14 - w - 3, y - 2, TUBE_X - 11, y + 9, 0x90000000);
                g.text(font, label, TUBE_X - 14 - w, y, c);
            }
        }
        // the little house, between the stop it left and the one it goes to
        float prev = s.stop() == 0 ? 0.0F : s.depths().get(s.stop() - 1);
        float to = s.depths().isEmpty() ? 1.0F : s.depths().get(Math.min(s.stop(), s.depths().size() - 1));
        float f = to <= prev ? 1.0F : Mth.clamp((depth - prev) / (to - prev), 0.0F, 1.0F);
        float y = Mth.lerp(f, at(s.stop(), n), at(s.stop() + 1, n));
        boolean bad = !AbyssClient.HOLES.isEmpty() || AbyssClient.CRACKS.size() >= 4;
        float swing = moving ? Mth.sin(now * 0.16F) * 0.7F : 0.0F;
        g.pose().pushMatrix();
        g.pose().translate(TUBE_X + 5.0F + swing, y);
        g.blit(RenderPipelines.GUI_TEXTURED, bad && ((int) (now / 6.0F)) % 2 == 0 ? HOUSE_BAD : HOUSE, -8, -9, 0.0F, 0.0F, 16, 16, 16, 16);
        g.pose().popMatrix();
        g.pose().popMatrix();
    }

    /** Where the stop {@code i} is in the tube (0 = the surface, {@code n} = the bottom): evenly, or the first ones would be one on the other. */
    private static float at(float i, int n) {
        return TUBE_Y + 6 + (TUBE_H - 14) * i / Math.max(1, n);
    }

    public static String metres(float depth) {
        return String.format(Locale.ITALIAN, "%,d m", Math.round(depth));
    }

    // ------------------------------------------------------------------ the state of the house

    private static void state(GuiGraphicsExtractor g, Font font, Net.AbyssState s, float partial, float now) {
        int x = 5;
        int y = 5;
        float full = Math.max(1, s.airFull());
        float air = Mth.clamp(AbyssClient.air(partial) / full, 0.0F, 1.0F);
        shownAir += (air - shownAir) * 0.12F;
        boolean leaking = s.leaking();
        boolean low = air < 0.34F;
        int row = air < 0.34F ? 32 : air < 0.67F ? 24 : 16;
        boolean blink = low && leaking && ((int) (now / 5.0F)) % 2 == 0;
        int fill = Math.round(92 * shownAir);
        g.blit(RenderPipelines.GUI_TEXTURED, AIR, x, y, 0.0F, 0.0F, 112, 14, 112, 48);
        if (fill > 0 && !blink) {
            // the bubbles in it drift to the left
            int shift = (int) (now * 0.5F) % 92;
            int first = Math.min(fill, 92 - shift);
            g.blit(RenderPipelines.GUI_TEXTURED, AIR, x + 16, y + 4, shift, row, first, 6, 112, 48);
            if (fill > first) {
                g.blit(RenderPipelines.GUI_TEXTURED, AIR, x + 16 + first, y + 4, 0.0F, row, fill - first, 6, 112, 48);
            }
        }
        if (leaking || air < 0.995F) {
            String secs = Mth.ceil(AbyssClient.air(partial) / 20.0F) + "s";
            g.text(font, secs, x + 116, y + 3, low ? RED : leaking ? ORANGE : CYAN);
        }
        y += 18;
        // a hole is an alarm, cracks are work to do
        int holes = AbyssClient.HOLES.size();
        int cracks = AbyssClient.CRACKS.size();
        if (holes > 0) {
            y = line(g, font, HOLE, "×" + holes, x, y, ((int) (now / 6.0F)) % 2 == 0 ? RED : 0xFFFFFFFF);
        }
        if (cracks > 0) {
            float worst = 0.0F;
            for (AbyssClient.Crack c : AbyssClient.CRACKS.values()) {
                worst = Math.max(worst, c.shown);
            }
            y = line(g, font, CRACK, "×" + cracks, x, y, worst > 0.67F ? ((int) (now / 5.0F)) % 2 == 0 ? RED : ORANGE : worst > 0.34F ? ORANGE : 0xFFFFFFFF);
        }
        if (holes == 0 && cracks == 0) {
            y = line(g, font, leaking || !s.closed() ? OPEN : CLOSED, "", x, y, CYAN);
        }
        Net.GameState game = ClientGame.state();
        int monsters = game == null ? 0 : game.left();
        if (monsters > 0) {
            y = line(g, font, MONSTER, "×" + monsters, x, y, 0xFFFFFFFF);
        }
        if (AbyssClient.depth(partial) >= s.dark()) {
            line(g, font, DARK, "", x, y, 0xFFFFFFFF);
        }
    }

    private static int line(GuiGraphicsExtractor g, Font font, Identifier icon, String text, int x, int y, int colour) {
        int w = 18 + (text.isEmpty() ? 0 : font.width(text) + 4);
        g.fill(x, y, x + w, y + 17, 0x80000000);
        g.blit(RenderPipelines.GUI_TEXTURED, icon, x + 1, y + 1, 0.0F, 0.0F, 16, 16, 16, 16);
        g.text(font, text, x + 19, y + 5, colour);
        return y + 19;
    }

    /** The last seconds of air, huge, over everything. */
    private static void airWarning(GuiGraphicsExtractor g, Font font, Net.AbyssState s, float partial, float now) {
        float left = AbyssClient.air(partial);
        if (!s.leaking() || left > 20.0F * 15.0F || ClientGame.is(Net.OUT)) {
            return;
        }
        int secs = Mth.ceil(left / 20.0F);
        float frac = secs - left / 20.0F;
        int mid = g.guiWidth() / 2;
        g.pose().pushMatrix();
        g.pose().translate(mid, g.guiHeight() * 0.62F);
        float k = left <= 0.0F ? 2.0F + 0.15F * Mth.sin(now * 0.5F) : 2.0F + 0.8F * (1.0F - frac) * (1.0F - frac);
        g.pose().scale(k, k);
        Component t = left <= 0.0F ? Component.translatable("ondate.abyss.hud.no_air") : Component.translatable("ondate.abyss.hud.air", secs);
        g.centeredText(font, t, 0, -4, ((int) (now / 5.0F)) % 2 == 0 ? RED : 0xFFFFFFFF);
        g.pose().popMatrix();
        // the edges close in
        float dark = Mth.clamp(1.0F - left / 300.0F, 0.0F, 1.0F);
        OndateHud.edges(g, ARGB.color((int) (190 * dark), 6, 10, 26), 26);
    }

    // ------------------------------------------------------------------ the stop

    private static void head(GuiGraphicsExtractor g, Font font, Net.AbyssState s, AbyssPhase phase, float partial, float now, int y) {
        int mid = g.guiWidth() / 2;
        float left = AbyssClient.remaining(partial);
        int stages = s.names().size() - 1 - (s.boss() ? 1 : 0);
        String name = s.stop() < s.names().size() ? s.names().get(s.stop()) : "";
        Component head;
        int colour = CYAN;
        Identifier clockIcon = CLOCK;
        boolean clock = false;
        switch (phase) {
            case BUILD -> {
                head = Component.translatable("ondate.abyss.hud.build");
                colour = 0xFFFFD23C;
                clockIcon = HAMMER;
                clock = true;
            }
            case SIREN -> {
                head = Component.translatable(left > 0.0F ? "ondate.abyss.hud.siren" : "ondate.abyss.hud.open");
                float p = 0.5F + 0.5F * Mth.sin(now * 0.5F);
                colour = ARGB.color(255, 255, (int) (70 + 120 * p), (int) (60 + 100 * p));
                clock = left > 0.0F;
            }
            case DIVE -> head = s.stop() == s.names().size() - 1 ? Component.translatable("ondate.abyss.hud.last_dive", name)
                    : Component.translatable("ondate.abyss.hud.dive", name);
            case STAGE -> {
                head = Component.translatable("ondate.abyss.hud.stage", s.stop() + 1, stages, name);
                clock = true;
            }
            case BOSS -> {
                head = Component.translatable("ondate.abyss.hud.boss", name);
                colour = RED;
                clock = left > 0.0F;
            }
            case VICTORY -> {
                head = Component.translatable("ondate.abyss.hud.victory");
                colour = 0xFFFFD700;
            }
            case DEFEAT -> {
                head = Component.translatable("ondate.abyss.hud.defeat");
                colour = 0xFFE04040;
            }
            default -> head = Component.empty();
        }
        String time = OndateHud.clock(left);
        String alive = s.alive() + "/" + s.members();
        boolean people = s.members() > 0 && phase.deep();
        boolean building = phase == AbyssPhase.BUILD || phase == AbyssPhase.SIREN;
        Component house = !building ? Component.empty() : s.closed() ? Component.translatable("ondate.abyss.hud.closed", s.cells())
                : Component.translatable("ondate.abyss.hud.not_closed");
        // the end of the journey is the next stop
        boolean end = s.stop() == s.names().size() - 1 && (phase == AbyssPhase.DIVE || phase == AbyssPhase.VICTORY);
        int row = 0;
        row += end ? 22 : 0;
        row += clock ? 18 + font.width(time) + 8 : 0;
        row += people ? 18 + font.width(alive) + 8 : 0;
        row += building ? 18 + font.width(house) + 6 : 0;
        int w = Math.max(font.width(head) + 14, row + 8);
        int h = row > 0 ? 34 : 15;
        g.fill(mid - w / 2, y, mid + w / 2, y + h, 0x90000810);
        g.fill(mid - w / 2, y + h, mid + w / 2, y + h + 1, (colour & 0x00FFFFFF) | 0xC0000000);
        g.centeredText(font, head, mid, y + 4, colour);
        int x = mid - row / 2;
        int ry = y + 16;
        if (end) {
            icon(g, BOTTOM, x, ry);
            x += 22;
        }
        if (clock) {
            icon(g, clockIcon, x, ry);
            boolean urgent = building && left <= 200.0F;
            g.text(font, time, x + 18, ry + 4, urgent && ((int) (now / 5.0F)) % 2 == 0 ? RED : 0xFFFFFFFF);
            x += 18 + font.width(time) + 8;
        }
        if (people) {
            icon(g, PLAYER, x, ry);
            g.text(font, alive, x + 18, ry + 4, s.alive() <= 1 ? 0xFFFF6060 : 0xFFFFFFFF);
            x += 18 + font.width(alive) + 8;
        }
        if (building) {
            icon(g, s.closed() ? CLOSED : OPEN, x, ry);
            g.text(font, house, x + 18, ry + 4, s.closed() ? 0xFF8CF29A : ORANGE);
        }
        if (ClientGame.is(Net.OUT) && phase.under()) {
            Component out = Component.translatable("ondate.hud.out");
            int ow = font.width(out) + 8;
            g.fill(mid - ow / 2, y + h + 4, mid + ow / 2, y + h + 16, 0x90000000);
            g.centeredText(font, out, mid, y + h + 6, 0xFFFF8080);
        }
    }

    private static void icon(GuiGraphicsExtractor g, Identifier tex, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
    }

    /** The last ten seconds on the surface: a huge number. */
    private static void count(GuiGraphicsExtractor g, Font font, AbyssPhase phase, float partial, float now) {
        float left = AbyssClient.remaining(partial);
        if (left > 0.0F && left <= 200.0F && !AbyssClient.paused()) {
            OndateHud.hugeNumber(g, font, left, phase == AbyssPhase.SIREN, now);
        }
    }
}
