package com.disabilities.client.hud;

import com.disabilities.Disabilities;
import com.disabilities.client.Fx;
import com.disabilities.client.Me;
import com.disabilities.client.screen.ChooserScreen;
import com.disabilities.condition.Condition;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Status;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;

/**
 * Screen effects: the dark half of a missing eye, the sun glare, tears, tunnel vision when out of
 * breath, red pulse when bleeding, the black of sleep, the tics' blinks, the amnesia flash, noise
 * that hurts, slaps, bumps on the head, a stuck back, the alien hand over the eyes, hearts an
 * analgesic player cannot see, and the player's own condition icons in the corner.
 */
public final class Overlays {
    private Overlays() {
    }

    private static final Identifier HALF = Disabilities.id("textures/gui/overlay/half.png");
    private static final Identifier GLARE = Disabilities.id("textures/gui/overlay/glare.png");
    private static final Identifier TEARS = Disabilities.id("textures/gui/overlay/tears.png");
    private static final Identifier TUNNEL = Disabilities.id("textures/gui/overlay/tunnel.png");
    private static final Identifier VIGNETTE = Disabilities.id("textures/gui/overlay/vignette.png");
    private static final Identifier COVER_HAND = Disabilities.id("textures/gui/overlay/cover_hand.png");
    private static final Identifier HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");

    private static float glare;
    private static float glareO;
    private static long sleepStart = -1;
    private static int ticks;

    // drawn from HudMixin, so they stay on screen with F1 too (no peeking with the HUD hidden)

    /** Every client tick: smooth values that should not jump. */
    public static void tick(Minecraft mc) {
        ticks++;
        LocalPlayer player = mc.player;
        glareO = glare;
        float target = 0.0F;
        if (player != null && Me.has(Condition.ALBINISM) && inSun(player)) {
            target = player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() ? 0.8F : 0.35F;
        }
        glare += (target - glare) * 0.1F;
        if (player != null && Me.asleep()) {
            if (sleepStart < 0) {
                sleepStart = ticks;
            }
        } else {
            sleepStart = -1;
        }
    }

    public static boolean inSun(LocalPlayer player) {
        Level level = player.level();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        return level.isBrightOutside() && !level.isRainingAt(head) && level.canSeeSky(head) && !player.isUnderWater();
    }

    private static void full(GuiGraphicsExtractor g, Identifier texture, int texW, int texH, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0, 0, g.guiWidth(), g.guiHeight(), texW, texH, texW, texH, color);
    }

    /** Under everything else: what the eyes see. */
    public static void vision(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float t = ticks + partial;
        Picks picks = Me.picks();
        Status status = Me.status();
        long now = Me.now();
        int w = g.guiWidth();
        int h = g.guiHeight();

        if (picks.has(Condition.ONE_EYE)) {
            full(g, HALF, 256, 16, 0xFFFFFFFF);
        }
        float glareNow = Mth.lerp(partial, glareO, glare);
        if (glareNow > 0.01F) {
            float flicker = 0.9F + 0.1F * Mth.sin(t * 0.37F);
            full(g, GLARE, 256, 256, ARGB.color(glareNow * flicker, 0xFFFFF4D8));
        }
        float burn = Fx.burnFlash(partial);
        if (burn > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color(burn * 0.35F, 0xFF4010));
        }
        float tears = Fx.tears(partial);
        if (tears > 0.0F) {
            full(g, TEARS, 256, 256, ARGB.white(tears * 0.85F));
        }
        if (picks.has(Condition.ASTHMA)) {
            float air = player.getAirSupply() / (float) player.getMaxAirSupply();
            if (air < 0.5F && !player.isUnderWater()) {
                float k = (0.5F - air) / 0.5F;
                float breath = 0.5F + 0.5F * Mth.sin(t * 0.35F);
                full(g, TUNNEL, 256, 256, ARGB.black(Mth.clamp(k * (0.7F + 0.25F * breath), 0.0F, 0.95F)));
            }
        }
        if (status.winded(now)) {
            float breath = 0.5F + 0.5F * Mth.sin(t * 0.45F);
            full(g, VIGNETTE, 256, 256, ARGB.color(0.35F + 0.2F * breath, 0xFF000000));
        }
        if (status.bleeding(now)) {
            float beat = heartbeat(t);
            full(g, VIGNETTE, 256, 256, ARGB.color(0.5F + 0.45F * beat, 0xFFC00000));
            full(g, VIGNETTE, 256, 256, ARGB.color(0.25F * beat, 0xFFFF2020));
        }
        float fear = Fx.fear(partial);
        if (fear > 0.02F) {
            full(g, VIGNETTE, 256, 256, ARGB.color(fear * 0.55F, 0xFF102018));
        }
        if (picks.has(Condition.HYPERACUSIS)) {
            // the noise around builds up at the edges; past the limit it hurts
            float noise = Mth.clamp(Fx.noise(partial) / Fx.NOISE_PAIN, 0.0F, 1.0F);
            if (noise > 0.2F) {
                float k = (noise - 0.2F) / 0.8F;
                full(g, VIGNETTE, 256, 256, ARGB.color(k * (0.35F + 0.15F * Mth.sin(t * 0.9F)), 0xFFFF8C1A));
            }
            float pain = Fx.earPainLevel(partial);
            if (pain > 0.0F) {
                float pulse = 0.5F + 0.5F * Mth.sin(t * 1.7F);
                full(g, VIGNETTE, 256, 256, ARGB.color(pain * (0.55F + 0.3F * pulse), 0xFFFF6A00));
                full(g, VIGNETTE, 256, 256, ARGB.color(pain * 0.35F * pulse, 0xFFFFF0C0));
            }
        }
        float slap = Fx.slapFlash(partial);
        if (slap > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color(slap * 0.3F, 0xFFFF2020));
            full(g, VIGNETTE, 256, 256, ARGB.color(slap * 0.8F, 0xFFD01010));
        }
        float spasm = Fx.spasmFlash(partial);
        if (spasm > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color(spasm * 0.25F, 0xFFFFFFFF));
            full(g, VIGNETTE, 256, 256, ARGB.color(spasm * 0.7F, 0xFF6A2AB0));
        }
        if (status.spasm(now)) {
            full(g, VIGNETTE, 256, 256, ARGB.color(0.35F + 0.1F * Mth.sin(t * 0.5F), 0xFF4A2080));
        }
        float bonk = Fx.bonk(partial);
        if (bonk > 0.0F) {
            stars(g, mc, t, bonk);
        }
        MoreOverlays.vision(g, partial, t);
        if (!mc.debugEntries.isOverlayVisible() && !mc.gui.hud.isHidden()) {
            badges(g, picks);
            MoreOverlays.hud(g, t);
        }
    }

    /** Little stars going round after a giant bumps their head. */
    private static void stars(GuiGraphicsExtractor g, Minecraft mc, float t, float alpha) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float cx = w / 2.0F;
        float cy = h * 0.3F;
        for (int i = 0; i < 6; i++) {
            float a = t * 0.25F + i * Mth.TWO_PI / 6.0F;
            float x = cx + Mth.cos(a) * w * 0.12F;
            float y = cy + Mth.sin(a) * h * 0.05F;
            float scale = 1.6F + 0.5F * Mth.sin(a);
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(scale, scale);
            int color = i % 2 == 0 ? 0xFFFFE040 : 0xFFFFFFFF;
            g.centeredText(mc.font, Component.literal("\u2605"), 0, -4, ARGB.color(alpha, color));
            g.pose().popMatrix();
        }
    }

    /** Analgesia: in place of the hearts, empty containers and a question mark. */
    public static void unknownHearts(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        int left = g.guiWidth() / 2 - 91;
        int top = g.guiHeight() - 39;
        for (int i = 0; i < 10; i++) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER, left + i * 8, top, 9, 9);
        }
        float t = ticks + delta.getGameTimeDeltaPartialTick(false);
        int shade = 0xFF000000 | (int) (170 + 60 * (0.5F + 0.5F * Mth.sin(t * 0.15F))) * 0x010101;
        g.centeredText(mc.font, Component.literal("? ? ?"), left + 40, top + 1, shade);
    }

    /** Two quick beats then a pause, 0-1. */
    private static float heartbeat(float t) {
        float phase = (t % 20.0F) / 20.0F;
        float a = Math.max(0.0F, 1.0F - Math.abs(phase - 0.08F) * 14.0F);
        float b = Math.max(0.0F, 1.0F - Math.abs(phase - 0.24F) * 14.0F);
        return Math.max(a, b * 0.7F);
    }

    /** The player's own conditions, small, top left. */
    private static void badges(GuiGraphicsExtractor g, Picks picks) {
        if (AllHud.list(g)) {
            // every one of them (1.3.0): the list is on the other side
            return;
        }
        // while the new cards are on screen, the icons wait for them to land here
        if (picks.isEmpty() || com.disabilities.client.RerollClient.revealing()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // with Minecraft Letale its guide is in this corner: the icons go under it
        int y = com.disabilities.client.compat.LetaleClient.badgesTop();
        for (Condition c : picks.list()) {
            g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.icon(c), 4, y, 0, 0, 12, 12, 16, 16, 16, 16, ARGB.white(0.85F));
            g.pose().pushMatrix();
            g.pose().translate(19, y + 3);
            g.pose().scale(0.75F, 0.75F);
            g.text(mc.font, c.displayName(), 0, 0, ARGB.color(0.85F, 0xFF000000 | c.color));
            g.pose().popMatrix();
            y += 14;
        }
        RerollHud.timer(g, 4, y + 2);
    }

    /** Over everything else: sleep, blinks, the amnesia flash. */
    public static void blackout(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        MoreOverlays.blackout(g, partial, ticks + partial);
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (sleepStart >= 0) {
            float t = ticks - sleepStart + partial;
            float k = Mth.clamp(t / 12.0F, 0.0F, 1.0F);
            g.fill(0, 0, w, h, ARGB.black(k * 0.97F));
            if (k > 0.5F) {
                float bob = Mth.sin(t * 0.12F) * 3.0F;
                String z = t % 60 < 20 ? "Z" : t % 60 < 40 ? "Zz" : "Zzz";
                g.pose().pushMatrix();
                g.pose().translate(w / 2.0F, h / 2.0F - 20 + bob);
                g.pose().scale(3.0F, 3.0F);
                g.centeredText(mc.font, Component.literal(z), 0, 0, ARGB.color(k, 0xFFAAC8FF));
                g.pose().popMatrix();
                g.centeredText(mc.font, Component.translatable("disabilities.hud.asleep"), w / 2, h / 2 + 18, ARGB.color(k * 0.8F, 0xFFB0B0B0));
            }
        }
        if (Fx.blinking()) {
            g.fill(0, 0, w, h, 0xFF000000);
        }
        float cover = Fx.cover(partial);
        if (cover > 0.0F) {
            // the alien hand comes up from below and stays over the eyes
            float slide = (1.0F - cover) * h * 0.9F;
            float shake = Mth.sin((ticks + partial) * 1.3F) * 2.0F;
            g.pose().pushMatrix();
            g.pose().translate(shake, slide);
            g.blit(RenderPipelines.GUI_TEXTURED, COVER_HAND, 0, 0, 0, 0, w, h, 512, 288, 512, 288, ARGB.white(Math.min(1.0F, cover * 1.4F)));
            g.pose().popMatrix();
        }
        float forgot = Fx.forgotFlash(partial);
        if (forgot > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color(forgot * 0.45F, 0xFF7A3AB0));
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, h / 2.0F - 30);
            float s = 4.0F + (1.0F - forgot) * 3.0F;
            g.pose().scale(s, s);
            g.centeredText(mc.font, Component.literal("?"), 0, 0, ARGB.color(forgot, 0xFFE8D0FF));
            g.pose().popMatrix();
        }
    }
}
