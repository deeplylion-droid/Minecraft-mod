package com.letale.client.hud;

import com.letale.ModSounds;
import com.letale.client.run.DeathCinematic;
import com.letale.client.run.RunClient;
import com.letale.client.run.WakeUp;
import com.letale.data.ModData;
import com.letale.data.Vitals;
import com.letale.net.Net;
import com.letale.run.Clock;
import com.letale.run.Run;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The HUD of the attempts: top right the attempt, its clock (big) and the record; next to the hearts
 * the locked ones (a padlock in every heart that can still be won) and at which level the next one
 * comes; a new heart pops in with a glow.
 */
public final class RunHud {
    private RunHud() {
    }

    private static final Identifier LOCK = Identifier.fromNamespaceAndPath("letale", "textures/gui/lock.png");
    private static long unlockMs = -1;
    private static int unlockHearts;

    public static void unlocked(Net.HeartUnlock packet) {
        unlockMs = System.currentTimeMillis();
        unlockHearts = packet.hearts();
    }

    private static boolean hidden() {
        return DeathCinematic.playing() || WakeUp.playing();
    }

    /** Top right: the attempt and its clock. */
    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Net.RunState s = RunClient.state();
        LocalPlayer p = mc.player;
        if (s == null || p == null || mc.level == null || hidden()) {
            return;
        }
        Run.Phase phase = Run.Phase.byId(s.phase());
        Font font = mc.font;
        int w = g.guiWidth();
        // under the effect icons of vanilla
        boolean good = false;
        boolean bad = false;
        for (MobEffectInstance e : p.getActiveEffects()) {
            if (!e.showIcon()) {
                continue;
            }
            if (e.getEffect().value().isBeneficial()) {
                good = true;
            } else {
                bad = true;
            }
        }
        // vanilla always puts the harmful row at y 27, even when there is no beneficial row above it
        int y = bad ? 4 + 52 : good ? 4 + 26 : 4;
        int right = w - 6;
        long now = mc.level.getGameTime();
        long ticks;
        if (phase == Run.Phase.WON) {
            ticks = s.wonTicks();
        } else if (s.runStart() < 0 || phase != Run.Phase.PLAYING) {
            ticks = 0;
        } else {
            ticks = Math.max(0, now - s.runStart());
        }
        Component attempt = Component.translatable("letale.hud.attempt", s.attempt()).withStyle(ChatFormatting.BOLD);
        g.text(font, attempt, right - font.width(attempt), y, phase == Run.Phase.WON ? 0xFFFFD040 : 0xFFE03030, true);
        y += 11;
        String clock = Clock.format(ticks);
        g.pose().pushMatrix();
        g.pose().translate(right, y);
        g.pose().scale(2.0F, 2.0F);
        g.text(font, clock, -font.width(clock), 0, phase == Run.Phase.WON ? 0xFFFFE070 : 0xFFFFFFFF, true);
        g.pose().popMatrix();
        y += 20;
        Component best = Component.translatable("letale.hud.best", Clock.format(Math.max(s.best(), phase == Run.Phase.PLAYING ? ticks : 0)), s.deaths());
        g.text(font, best, right - font.width(best), y, 0xFFB0B0B0, true);
        if (phase == Run.Phase.WON) {
            Component won = Component.translatable("letale.hud.won").withStyle(ChatFormatting.BOLD);
            g.text(font, won, right - font.width(won), y + 11, 0xFFFFD040, true);
        }
    }

    // ------------------------------------------------------------------ the hearts

    /** How many hearts the levels give at {@code level}. */
    private static int fromLevels(Net.RunState s, int level) {
        return s.levelsPerHeart() <= 0 ? 0 : Math.min(s.levelHearts(), level / s.levelsPerHeart());
    }

    /** After vanilla's hearts: the padlocks of the hearts still to win, and the level of the next. */
    public static void hearts(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Net.RunState s = RunClient.state();
        LocalPlayer p = mc.player;
        if (s == null || p == null || p.isCreative() || p.isSpectator() || hidden() || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) {
            return;
        }
        Vitals v = ModData.vitals(p);
        int max = (int) Math.ceil(p.getAttributeValue(Attributes.MAX_HEALTH) / 2.0);
        int cap = s.baseHearts() + s.levelHearts() + s.craftedMax();
        int absorption = (int) Math.ceil(p.getAbsorptionAmount() / 2.0F);
        if (max + absorption > 10) {
            return;
        }
        int xLeft = g.guiWidth() / 2 - 91;
        int yLine = g.guiHeight() - 39;
        int locked = Math.min(10, cap) - max - absorption;
        float time = p.tickCount + delta.getGameTimeDeltaPartialTick(false);
        for (int i = 0; i < locked; i++) {
            int x = xLeft + (max + absorption + i) * 8;
            int alpha = i == 0 ? (int) (200 + 55 * Mth.sin(time * 0.15F)) : 150;
            g.blit(RenderPipelines.GUI_TEXTURED, LOCK, x, yLine, 0.0F, 0.0F, 9, 9, 9, 9, 9, 9, ARGB.color(alpha, 255, 255, 255));
        }
        // the next heart: at which level (or crafted)
        Font font = mc.font;
        int have = fromLevels(s, v.bestLevel());
        Component next;
        if (have < s.levelHearts() && s.levelsPerHeart() > 0) {
            next = Component.translatable("letale.hud.next_level", (have + 1) * s.levelsPerHeart());
        } else if (v.crafted() < s.craftedMax()) {
            next = Component.translatable("letale.hud.next_craft");
        } else {
            next = null;
        }
        if (next != null && locked > 0) {
            g.text(font, next, xLeft - 4 - font.width(next), yLine + 1, 0xFFE0A0A0, true);
        }
        // a heart just won: a big one flies into its place
        if (unlockMs > 0) {
            float t = (System.currentTimeMillis() - unlockMs) / 1000.0F;
            if (t > 1.6F) {
                unlockMs = -1;
            } else {
                int slot = Math.max(0, Math.min(9, unlockHearts - 1));
                float k = Mth.clamp(t / 0.9F, 0.0F, 1.0F);
                k = 1.0F - (1.0F - k) * (1.0F - k);
                float cx = Mth.lerp(k, g.guiWidth() / 2.0F, xLeft + slot * 8 + 4.5F);
                float cy = Mth.lerp(k, g.guiHeight() / 2.0F - 30.0F, yLine + 4.5F);
                float scale = Mth.lerp(k, 5.0F, 1.0F);
                int a = (int) (255 * (t < 1.2F ? 1.0F : 1.0F - (t - 1.2F) / 0.4F));
                g.pose().pushMatrix();
                g.pose().translate(cx, cy);
                g.pose().scale(scale, scale);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/heart/full"), -4, -4, 9, 9, ARGB.color(a, 255, 255, 255));
                g.pose().popMatrix();
            }
        }
    }

    public static void playUnlockSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEART_UNLOCK, 1.0F, 1.0F));
    }
}
