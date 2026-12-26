package com.ondate.client.hud;

import com.ondate.Ondate;
import com.ondate.ModSounds;
import com.ondate.client.ClientGame;
import com.ondate.client.Sounds;
import com.ondate.client.fx.Shake;
import com.ondate.game.Phase;
import com.ondate.net.Fx;
import com.ondate.net.Net;
import com.ondate.scenario.Side;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * What everybody sees: a panel at the top with the wave, the countdown, the creatures left, the players still
 * alive and arrows towards the side the wave comes from; big titles in the middle for the big moments; the
 * last ten seconds as a huge number; the red border of the siren. Drawn after the rest of the HUD and also
 * with F1 (the director can hide it with its key).
 */
public final class OndateHud {
    private OndateHud() {
    }

    private static final Identifier ICON_WAVE = Ondate.id("textures/gui/hud/ondata.png");
    private static final Identifier ICON_MOB = Ondate.id("textures/gui/hud/mob.png");
    private static final Identifier ICON_DINO = Ondate.id("textures/gui/hud/dino.png");
    private static final Identifier ICON_PLAYER = Ondate.id("textures/gui/hud/giocatore.png");
    private static final Identifier ICON_BOSS = Ondate.id("textures/gui/hud/boss.png");
    private static final Identifier ICON_CLOCK = Ondate.id("textures/gui/hud/orologio.png");
    private static final Identifier ICON_PAUSE = Ondate.id("textures/gui/hud/pausa.png");
    private static final Identifier ICON_ARROW = Ondate.id("textures/gui/hud/freccia.png");
    private static final Identifier ICON_HAMMER = Ondate.id("textures/gui/hud/martello.png");

    /** Hidden with the key (for a clean shot). */
    public static boolean hidden;

    // ------------------------------------------------------------------ the big titles

    private static Component title = Component.empty();
    private static Component subtitle = Component.empty();
    private static int titleColour = 0xFFFFFFFF;
    private static long titleAt = -1000;
    private static int titleTicks = 60;

    public static void show(Component t, Component sub, int colour, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        title = t;
        subtitle = sub;
        titleColour = colour;
        titleTicks = ticks;
        titleAt = mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** A moment from the server. */
    public static void event(Net.Event e) {
        switch (e.kind()) {
            case Fx.PREPARE -> {
                show(Component.translatable("ondate.title.prepare"), Component.translatable("ondate.title.prepare.sub", e.number()), 0xFFFFD23C, 90);
                Sounds.ui(SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F, 1.0F);
                Sounds.ui(ModSounds.COUNT_END, 0.8F, 0.8F);
            }
            case Fx.ALARM -> {
                boolean boss = !e.text().isEmpty();
                Component t = boss ? Component.translatable("ondate.title.boss_coming")
                        : Component.translatable("ondate.title.alarm", e.number());
                show(t, e.strength() >= 2.0F ? Component.translatable("ondate.title.red_alert") : Component.translatable("ondate.title.alarm.sub"),
                        0xFFFF4A3A, 70);
            }
            case Fx.WAVE -> {
                Component sub = e.text().isEmpty() ? Component.empty() : Component.literal(e.text());
                show(Component.translatable("ondate.title.wave", e.number()), sub, 0xFFFF7A2E, 70);
                Sounds.ui(ModSounds.WAVE_START, 1.0F, 1.0F);
            }
            case Fx.CLEARED -> {
                if (e.strength() < 0.0F) {
                    // the time of the wave is over, but some creatures are still around
                    show(Component.translatable("ondate.title.timeup"), Component.translatable("ondate.title.timeup.sub", e.text()), 0xFFFFA040, 70);
                    Sounds.ui(ModSounds.WAVE_CLEARED, 0.8F, 0.75F);
                } else {
                    show(Component.translatable("ondate.title.cleared", e.number()),
                            e.strength() > 0.0F ? Component.empty() : Component.translatable("ondate.title.cleared.sub"), 0xFF6CF07A, 70);
                    Sounds.ui(ModSounds.WAVE_CLEARED, 1.0F, 1.0F);
                }
            }
            case Fx.BOSS -> {
                show(Component.literal(e.text().toUpperCase(java.util.Locale.ROOT)), Component.translatable("ondate.title.boss.sub"), 0xFFE03030, 100);
                Sounds.ui(ModSounds.BOSS_ARRIVES, 1.0F, 1.0F);
            }
            case Fx.VICTORY -> {
                show(Component.translatable("ondate.title.victory"), Component.translatable("ondate.title.victory.sub", (int) e.strength()), 0xFFFFD700,
                        200);
                Sounds.ui(ModSounds.VICTORY, 1.0F, 1.0F);
            }
            case Fx.DEFEAT -> {
                show(Component.translatable("ondate.title.defeat"), Component.translatable("ondate.title.defeat.sub", e.number()), 0xFFB0202A, 200);
                Sounds.ui(ModSounds.DEFEAT, 1.0F, 1.0F);
            }
            case Fx.PLAYER_OUT -> {
                show(Component.translatable("ondate.title.out", e.text()), Component.translatable("ondate.title.out.sub", e.number()), 0xFFFF6060, 60);
                Sounds.ui(SoundEvents.BELL_BLOCK, 0.5F, 0.8F);
            }
            case Fx.SHAKE -> Shake.start(e.strength(), Math.max(4, e.number()));
            case Fx.PAUSED -> {
                if (e.number() == 1) {
                    Sounds.ui(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 1.0F);
                } else {
                    show(Component.translatable("ondate.title.resume"), Component.empty(), 0xFF6CF07A, 30);
                    Sounds.ui(SoundEvents.NOTE_BLOCK_PLING.value(), 1.2F, 0.8F);
                }
            }
            case Fx.STOPPED -> {
                show(Component.translatable("ondate.title.stopped"), e.text().isEmpty() ? Component.empty() : Component.literal(e.text()), 0xFFC0C0C0, 50);
                Sounds.stop();
            }
            case Fx.CLICK -> {
                if (e.number() != 0) {
                    Sounds.ui(SoundEvents.VILLAGER_NO, 1.0F, 0.6F);
                }
            }
            case Fx.TIME -> Sounds.ui(SoundEvents.NOTE_BLOCK_HAT.value(), e.number() > 0 ? 1.4F : 0.8F, 0.8F);
            default -> com.ondate.client.abyss.AbyssEvents.event(e);
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Net.GameState s = ClientGame.state();
        if (player == null || mc.level == null) {
            return;
        }
        com.ondate.client.abyss.Curtain.lens(g, partial);
        if (hidden) {
            com.ondate.client.abyss.Curtain.draw(g);
            return;
        }
        Font font = mc.font;
        float now = mc.level.getGameTime() + partial;
        if (com.ondate.client.abyss.AbyssClient.running()) {
            com.ondate.client.abyss.AbyssHud.draw(g, font, partial, now);
        } else if (s != null && !ClientGame.is(Net.ABYSS)) {
            Phase phase = ClientGame.phase();
            if (phase == Phase.ALARM && !ClientGame.paused()) {
                border(g, now, s.alarm() >= 2);
            }
            if (phase.running()) {
                int bars = bossBars(g);
                int top = bars > 0 ? 22 + 19 * (Math.min(bars, 4) - 1) : 3;
                panel(g, font, s, phase, player, partial, now, top);
                countdown(g, font, phase, partial, now);
                if (ClientGame.paused()) {
                    paused(g, font, now);
                }
            }
        }
        com.ondate.client.abyss.Curtain.draw(g);
        titles(g, font, now);
    }

    /** How many boss bars there are, to stay under them (drawn here too when the HUD is hidden with F1, for the recordings). */
    public static int bossBars(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        int bars = ((com.ondate.client.mixin.BossHealthOverlayAccessor) mc.gui.hud.getBossOverlay()).ondate$events().size();
        if (bars > 0 && mc.gui.hud.isHidden()) {
            mc.gui.hud.getBossOverlay().extractRenderState(g);
        }
        return bars;
    }

    /** A colour that closes in from the edges of the screen, {@code depth} pixels deep. */
    public static void edges(GuiGraphicsExtractor g, int colour, int depth) {
        int W = g.guiWidth();
        int H = g.guiHeight();
        int a = colour >>> 24;
        if (a < 4) {
            return;
        }
        int clear = colour & 0x00FFFFFF;
        g.fillGradient(0, 0, W, depth, colour, clear);
        g.fillGradient(0, H - depth, W, H, clear, colour);
        for (int i = 0; i < depth; i += 2) {
            int c = clear | a * (depth - i) / depth << 24;
            g.fill(i, 0, i + 2, H, c);
            g.fill(W - i - 2, 0, W - i, H, c);
        }
    }

    /** The panel at the top. */
    private static void panel(GuiGraphicsExtractor g, Font font, Net.GameState s, Phase phase, LocalPlayer player, float partial, float now,
                              int y) {
        int mid = g.guiWidth() / 2;
        Component head;
        int colour = 0xFFFFFFFF;
        float left = ClientGame.remaining(partial);
        String clock = clock(left);
        switch (phase) {
            case PREPARING -> {
                head = Component.translatable("ondate.hud.prepare");
                colour = 0xFFFFD23C;
            }
            case ALARM -> {
                head = s.wave() > s.waves() ? Component.translatable("ondate.hud.boss_coming")
                        : Component.translatable("ondate.hud.alarm", s.wave(), s.waves());
                float p = 0.5F + 0.5F * Mth.sin(now * 0.5F);
                colour = ARGB.color(255, 255, (int) (70 + 120 * p), (int) (60 + 100 * p));
            }
            case WAVE -> {
                head = s.waveName().isEmpty() ? Component.translatable("ondate.hud.wave", s.wave(), s.waves())
                        : Component.translatable("ondate.hud.wave_named", s.wave(), s.waves(), s.waveName());
                colour = 0xFFFF9A4A;
            }
            case PAUSE -> {
                if (s.left() > 0) {
                    // its time is over but some are still around: no "beaten"
                    head = Component.translatable("ondate.hud.pause_left", s.left());
                    colour = 0xFFFFC060;
                } else {
                    head = Component.translatable("ondate.hud.pause", s.wave());
                    colour = 0xFF8CF29A;
                }
            }
            case BOSS -> {
                head = Component.translatable("ondate.hud.boss", s.boss());
                colour = 0xFFFF5050;
            }
            case VICTORY -> {
                head = Component.translatable("ondate.hud.victory");
                colour = 0xFFFFD700;
            }
            case DEFEAT -> {
                head = Component.translatable("ondate.hud.defeat");
                colour = 0xFFE04040;
            }
            default -> head = Component.empty();
        }
        // the second row: icons and numbers
        int row = 0;
        boolean countdown = phase == Phase.PREPARING || phase == Phase.ALARM || phase == Phase.PAUSE;
        boolean fighting = phase == Phase.WAVE || phase == Phase.BOSS;
        String mobs = String.valueOf(s.left());
        String alive = s.alive() + "/" + s.members();
        int width = font.width(head) + 12;
        int rowWidth = 0;
        if (countdown) {
            rowWidth += 18 + font.width(clock) + 8;
        }
        if (fighting || phase == Phase.PAUSE && s.left() > 0) {
            rowWidth += 18 + font.width(mobs) + 8;
        }
        if (s.members() > 0 && phase != Phase.PREPARING) {
            rowWidth += 18 + font.width(alive) + 8;
        }
        int arrows = arrows(s.sides());
        boolean showSides = (phase == Phase.PREPARING || phase == Phase.ALARM || phase == Phase.WAVE || phase == Phase.PAUSE || phase == Phase.BOSS)
                && s.sides() != 0;
        if (showSides) {
            rowWidth += arrows * 18 + ((s.sides() & Side.CASUALE.bit()) != 0 ? font.width("?") + 4 : 0) + 4;
        }
        width = Math.max(width, rowWidth + 8);
        int h = rowWidth > 0 ? 34 : 15;
        g.fill(mid - width / 2, y, mid + width / 2, y + h, 0x90000000);
        g.fill(mid - width / 2, y + h, mid + width / 2, y + h + 1, (colour & 0x00FFFFFF) | 0xC0000000);
        g.centeredText(font, head, mid, y + 4, colour);
        if (rowWidth > 0) {
            int x = mid - rowWidth / 2;
            int ry = y + 16;
            if (countdown) {
                icon(g, phase == Phase.PREPARING ? ICON_HAMMER : ICON_CLOCK, x, ry);
                boolean urgent = left <= 200.0F;
                int c = urgent ? (((int) (now / 5.0F)) % 2 == 0 ? 0xFFFF5050 : 0xFFFFFFFF) : 0xFFFFFFFF;
                g.text(font, clock, x + 18, ry + 4, c);
                x += 18 + font.width(clock) + 8;
            }
            if (fighting || phase == Phase.PAUSE && s.left() > 0) {
                icon(g, phase == Phase.BOSS ? ICON_BOSS : s.scenario().toLowerCase(java.util.Locale.ROOT).contains("dino") ? ICON_DINO : ICON_MOB, x, ry);
                g.text(font, mobs, x + 18, ry + 4, 0xFFFFFFFF);
                x += 18 + font.width(mobs) + 8;
            }
            if (s.members() > 0 && phase != Phase.PREPARING) {
                icon(g, ICON_PLAYER, x, ry);
                g.text(font, alive, x + 18, ry + 4, s.alive() <= 1 ? 0xFFFF6060 : 0xFFFFFFFF);
                x += 18 + font.width(alive) + 8;
            }
            if (showSides) {
                float yaw = player.getYRot();
                for (Side side : Side.values()) {
                    if (side.fixed() && (s.sides() & side.bit()) != 0) {
                        arrow(g, x + 8, ry + 8, side, yaw);
                        x += 18;
                    }
                }
                if ((s.sides() & Side.CASUALE.bit()) != 0) {
                    g.text(font, "?", x + 2, ry + 4, 0xFFFFB040);
                }
            }
        }
        // out of the game: watching
        if (ClientGame.is(Net.OUT) && phase != Phase.VICTORY && phase != Phase.DEFEAT) {
            Component out = Component.translatable("ondate.hud.out");
            int ow = font.width(out) + 8;
            g.fill(mid - ow / 2, y + h + 4, mid + ow / 2, y + h + 16, 0x90000000);
            g.centeredText(font, out, mid, y + h + 6, 0xFFFF8080);
        }
    }

    private static int arrows(int mask) {
        int n = 0;
        for (Side side : Side.values()) {
            if (side.fixed() && (mask & side.bit()) != 0) {
                n++;
            }
        }
        return n;
    }

    private static void icon(GuiGraphicsExtractor g, Identifier tex, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
    }

    /** An arrow towards a side of the bunker, turned with the player's view (up = in front). */
    private static void arrow(GuiGraphicsExtractor g, int cx, int cy, Side side, float playerYaw) {
        // the yaw of a player looking towards that side
        float sideYaw = (float) (Math.atan2(-side.dx, side.dz) * Mth.RAD_TO_DEG);
        float rel = Mth.wrapDegrees(sideYaw - playerYaw);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(rel * Mth.DEG_TO_RAD);
        g.blit(RenderPipelines.GUI_TEXTURED, ICON_ARROW, -8, -8, 0.0F, 0.0F, 16, 16, 16, 16);
        g.pose().popMatrix();
    }

    /** The last ten seconds: a huge number in the middle. */
    private static void countdown(GuiGraphicsExtractor g, Font font, Phase phase, float partial, float now) {
        if (phase != Phase.PREPARING && phase != Phase.PAUSE && phase != Phase.ALARM || ClientGame.paused()) {
            return;
        }
        float left = ClientGame.remaining(partial);
        if (left <= 0.0F || left > 200.0F) {
            return;
        }
        hugeNumber(g, font, left, phase == Phase.ALARM, now);
    }

    /** The seconds left, huge, in the middle (red with the siren). */
    public static void hugeNumber(GuiGraphicsExtractor g, Font font, float left, boolean alarm, float now) {
        int secs = Mth.ceil(left / 20.0F);
        float frac = secs - left / 20.0F;
        float scale = 5.0F + 2.0F * (1.0F - frac) * (1.0F - frac);
        int alpha = (int) (255 * Mth.clamp(1.2F - frac, 0.25F, 1.0F));
        int colour = alarm ? ARGB.color(alpha, 255, 80, 60) : secs <= 3 ? ARGB.color(alpha, 255, 90, 70) : ARGB.color(alpha, 255, 230, 120);
        String text = String.valueOf(secs);
        g.pose().pushMatrix();
        // under the title while one is showing (the siren's "ALLARME!"), so they do not overlap; it glides
        // down and up with the title's fade
        float age = now - titleAt;
        float under = age < 0.0F || age > titleTicks ? 0.0F
                : Math.min(Mth.clamp(age / 6.0F, 0.0F, 1.0F), Mth.clamp((titleTicks - age) / 12.0F, 0.0F, 1.0F));
        g.pose().translate(g.guiWidth() / 2.0F, g.guiHeight() * Mth.lerp(under, 0.36F, 0.66F));
        g.pose().scale(scale, scale);
        g.centeredText(font, text, 0, -4, colour);
        g.pose().popMatrix();
    }

    public static void paused(GuiGraphicsExtractor g, Font font, float now) {
        int mid = g.guiWidth() / 2;
        int y = (int) (g.guiHeight() * 0.42F);
        // the director's pause, or the game waiting for the players still in it, who are all offline
        boolean waiting = ClientGame.is(Net.WAITING);
        Component t = Component.translatable(waiting ? "ondate.hud.waiting" : "ondate.hud.paused");
        int w = font.width(t);
        float scale = Math.min(2.5F, (g.guiWidth() - 16) / (float) (w + 20));
        g.pose().pushMatrix();
        g.pose().translate(mid, y);
        g.pose().scale(scale, scale);
        g.fill(-w / 2 - 14, -3, w / 2 + 4, 11, 0x90000000);
        g.blit(RenderPipelines.GUI_TEXTURED, ICON_PAUSE, -w / 2 - 13, -2, 0.0F, 0.0F, 12, 12, 16, 16, 16, 16);
        g.centeredText(font, t, 4, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    /** The red border of the siren (stronger and faster with the maximum alert). */
    private static void border(GuiGraphicsExtractor g, float now, boolean max) {
        float pulse = Math.max(0.0F, Mth.sin(now * (max ? 0.7F : 0.4F)));
        int a = (int) ((max ? 150 : 100) * pulse);
        if (a < 4) {
            return;
        }
        int W = g.guiWidth();
        int H = g.guiHeight();
        int n = max ? 10 : 6;
        for (int i = 0; i < n; i++) {
            int c = ARGB.color(a * (n - i) / n, 255, 20, 20);
            g.fill(i, i, W - i, i + 1, c);
            g.fill(i, H - i - 1, W - i, H - i, c);
            g.fill(i, i + 1, i + 1, H - i - 1, c);
            g.fill(W - i - 1, i + 1, W - i, H - i - 1, c);
        }
    }

    private static void titles(GuiGraphicsExtractor g, Font font, float now) {
        if (Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen) {
            // it has its own big words in the same place
            return;
        }
        float age = now - titleAt;
        if (age < 0.0F || age > titleTicks) {
            return;
        }
        float in = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float out = Mth.clamp((titleTicks - age) / 12.0F, 0.0F, 1.0F);
        float k = Math.min(in, out);
        int a = (int) (255 * k);
        if (a < 6) {
            return;
        }
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() * 0.26F;
        float scale = 3.0F + (1.0F - in) * 1.5F;
        g.pose().pushMatrix();
        g.pose().translate(mid, y);
        g.pose().scale(scale, scale);
        g.centeredText(font, title, 0, 0, (titleColour & 0x00FFFFFF) | (a << 24));
        g.pose().popMatrix();
        if (!subtitle.getString().isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(mid, y + 12.0F * scale + 4.0F);
            g.pose().scale(1.5F, 1.5F);
            g.centeredText(font, subtitle, 0, 0, ARGB.color(a, 255, 255, 255));
            g.pose().popMatrix();
        }
    }

    public static String clock(float ticks) {
        int s = Math.max(0, Mth.ceil(ticks / 20.0F));
        return s >= 60 ? (s / 60) + ":" + String.format("%02d", s % 60) : s + "s";
    }
}
