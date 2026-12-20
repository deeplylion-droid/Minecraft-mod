package com.disabilities.client.hud;

import com.disabilities.Disabilities;
import com.disabilities.client.Me;
import com.disabilities.client.MoreFx;
import com.disabilities.client.compat.LetaleClient;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Symptoms;
import com.disabilities.server.MoreAilments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * What the six conditions of 1.2.0 put on the player's own screen: the tunnel of a panic attack, the
 * zig-zag aura and the throbbing of a migraine, the green of motion sickness and the splash of
 * vomit, the haze of a sugar too low or too high, the eyelids of a sleepwalker, the black of a faint,
 * the flash of a bone that cracks; and on the HUD the sugar meter and the casts.
 */
public final class MoreOverlays {
    private MoreOverlays() {
    }

    private static final Identifier TUNNEL = Disabilities.id("textures/gui/overlay/tunnel.png");
    private static final Identifier VIGNETTE = Disabilities.id("textures/gui/overlay/vignette.png");
    private static final Identifier AURA = Disabilities.id("textures/gui/overlay/aura.png");
    private static final Identifier VOMIT = Disabilities.id("textures/gui/overlay/vomit.png");

    private static void full(GuiGraphicsExtractor g, Identifier texture, int texW, int texH, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0, 0, g.guiWidth(), g.guiHeight(), texW, texH, texW, texH, color);
    }

    /** Under the HUD (from {@link Overlays#vision}): what the eyes see. */
    public static void vision(GuiGraphicsExtractor g, float partial, float t) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        Picks picks = Me.picks();
        long now = player.level().getGameTime();
        Symptoms s = ModData.symptoms(player);
        int w = g.guiWidth();
        int h = g.guiHeight();

        // motion sickness: the world goes green at the edges
        float q = MoreFx.queasy(partial);
        if (q > 0.3F) {
            float k = (q - 0.3F) / 0.7F;
            float breathe = 0.5F + 0.5F * Mth.sin(t * 0.12F);
            full(g, VIGNETTE, 256, 256, ARGB.color(k * (0.45F + 0.2F * breathe), 0xFF6A9A1E));
            g.fill(0, 0, w, h, ARGB.color(k * 0.12F, 0xFF9ACD32));
        }
        // diabetes: low sugar = dark, flickering edges; very high = a white haze
        if (picks.has(Condition.DIABETES)) {
            int band = MoreAilments.band(s.sugar());
            if (band == -1) {
                full(g, VIGNETTE, 256, 256, ARGB.color(0.3F + 0.08F * Mth.sin(t * 0.3F), 0xFF102040));
            } else if (band == -2) {
                float flicker = 0.5F + 0.5F * MoreFx.noise(7L, t * 0.08);
                full(g, TUNNEL, 256, 256, ARGB.color(0.55F + 0.25F * flicker, 0xFF000010));
                g.fill(0, 0, w, h, ARGB.color(0.12F * flicker, 0xFF000000));
            } else if (band == 2) {
                g.fill(0, 0, w, h, ARGB.color(0.14F + 0.04F * Mth.sin(t * 0.2F), 0xFFFFFFF0));
                full(g, VIGNETTE, 256, 256, ARGB.color(0.3F, 0xFFC8B040));
            }
        }
        // claustrophobia: the walls close in
        if (s.panicAttack(now)) {
            float beat = 0.5F + 0.5F * Mth.sin(t * 0.7F);
            full(g, TUNNEL, 256, 256, ARGB.color(0.75F + 0.2F * beat, 0xFF000000));
            full(g, VIGNETTE, 256, 256, ARGB.color(0.35F * beat, 0xFF901010));
        } else if (s.panic() >= 40) {
            float k = (s.panic() - 40) / 60.0F;
            full(g, TUNNEL, 256, 256, ARGB.color(k * 0.6F, 0xFF000000));
        }
        // migraine: the aura, then the throbbing (and the light hurts)
        if (s.aura(now)) {
            aura(g, t, s, now);
        }
        float flash = MoreFx.auraFlash(partial);
        if (flash > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color(flash * 0.25F, 0xFFFFFFFF));
        }
        if (s.headache(now)) {
            float throb = Mth.clamp(beat(t, 24.0F), 0.0F, 1.0F);
            full(g, VIGNETTE, 256, 256, ARGB.color(0.35F + 0.35F * throb, 0xFF500808));
            int light = player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition()));
            if (light >= MoreAilments.BRIGHT) {
                g.fill(0, 0, w, h, ARGB.color(0.22F + 0.1F * throb, 0xFFFFF8E8));
            }
        }
        // sleepwalking: the eyes nearly shut
        if (s.sleepwalking(now)) {
            float open = 0.16F + 0.05F * Mth.sin(t * 0.05F);
            int lid = (int) (h * (0.5F - open));
            g.fill(0, 0, w, lid, 0xF0000000);
            g.fillGradient(0, lid, w, lid + 18, 0xF0000000, 0x00000000);
            g.fill(0, h - lid, w, h, 0xF0000000);
            g.fillGradient(0, h - lid - 18, w, h - lid, 0x00000000, 0xF0000000);
            g.fill(0, 0, w, h, ARGB.color(0.18F, 0xFF203060));
        }
        // a bone cracks: white, then nothing
        float crack = MoreFx.crackFlash(partial);
        if (crack > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color(crack * 0.45F, 0xFFFFFFFF));
            full(g, VIGNETTE, 256, 256, ARGB.color(crack * 0.6F, 0xFFC8D8F0));
        }
        float vomit = MoreFx.vomitFlash(partial);
        if (vomit > 0.0F) {
            // the splash slides down the screen
            int top = (int) (h * (0.38F + (1.0F - vomit) * 0.5F));
            g.blit(RenderPipelines.GUI_TEXTURED, VOMIT, 0, top, 0, 0, w, h - top + (int) (h * 0.1F), 256, 128, 256, 128,
                    ARGB.white(Math.min(1.0F, vomit * 1.6F)));
        }
    }

    /** Two quick beats then a pause, 0-1, a beat every {@code period} ticks. */
    private static float beat(float t, float period) {
        float phase = (t % period) / period;
        float a = Math.max(0.0F, 1.0F - Math.abs(phase - 0.08F) * 10.0F);
        float b = Math.max(0.0F, 1.0F - Math.abs(phase - 0.28F) * 10.0F);
        return Math.max(a, b * 0.7F);
    }

    /** The scintillating crescent: it grows from the middle of the view outwards while the aura lasts, and flickers. */
    private static void aura(GuiGraphicsExtractor g, float t, Symptoms s, long now) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float left = s.auraUntil() - now;
        float k = Mth.clamp(1.0F - left / MoreAilments.AURA_TICKS, 0.0F, 1.0F);
        float size = Math.min(w, h) * (0.35F + 1.3F * k);
        float cx = w * 0.42F;
        float cy = h * 0.45F;
        float flicker = 0.65F + 0.35F * Math.abs(Mth.sin(t * 1.9F)) * (0.6F + 0.4F * MoreFx.noise(3L, t * 0.2));
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(t * 0.01F);
        int half = (int) (size / 2.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, AURA, -half, -half, 0, 0, half * 2, half * 2, 256, 256, 256, 256,
                ARGB.white(Mth.clamp(flicker * (k < 0.1F ? k / 0.1F : 1.0F), 0.0F, 1.0F)));
        g.pose().popMatrix();
    }

    /** Over the HUD (from {@link Overlays#blackout}): a faint. */
    public static void blackout(GuiGraphicsExtractor g, float partial, float t) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        long now = player.level().getGameTime();
        Symptoms s = ModData.symptoms(player);
        int w = g.guiWidth();
        int h = g.guiHeight();
        float faint = MoreFx.faintFlash(partial);
        if (s.fainted(now)) {
            float k = faint > 0.0F ? 1.0F - faint : 1.0F;
            float pulse = 0.5F + 0.5F * Mth.sin(t * 0.08F);
            g.fill(0, 0, w, h, ARGB.color(0.82F * k + 0.1F * pulse * k, 0xFF000008));
            g.centeredText(mc.font, Component.translatable("disabilities.hud.fainted"), w / 2, h / 2 - 10, ARGB.color(0.9F * k, 0xFF9AB8FF));
            g.centeredText(mc.font, Component.translatable("disabilities.hud.fainted_hint"), w / 2, h / 2 + 4, ARGB.color(0.75F * k, 0xFFC8C8C8));
        }
        if (s.sleepwalking(now)) {
            g.centeredText(mc.font, Component.translatable("disabilities.hud.sleepwalking"), w / 2, h / 2 + 20, 0xC0A0B0FF);
        }
    }

    // ---------------------------------------------------------------- on the HUD (hidden with F1)

    /** The sugar meter and the casts, left of the hotbar. */
    public static void hud(GuiGraphicsExtractor g, float t) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        long now = player.level().getGameTime();
        Symptoms s = ModData.symptoms(player);
        int w = g.guiWidth();
        int h = g.guiHeight();
        int x = w / 2 - 91 - 66;
        if (Me.has(Condition.DIABETES)) {
            int band = MoreAilments.band(s.sugar());
            int color = switch (band) {
                case -2 -> (System.currentTimeMillis() / 300) % 2 == 0 ? 0xFFFF4040 : 0xFFFFA0A0;
                case -1 -> 0xFF60A0FF;
                case 1 -> 0xFFFFC040;
                case 2 -> (System.currentTimeMillis() / 300) % 2 == 0 ? 0xFFFF8020 : 0xFFFFD090;
                default -> 0xFF80FF80;
            };
            // a little meter: the screen of the sensor
            g.fill(x - 2, h - 22, x + 60, h - 3, 0xC0101820);
            g.outline(x - 2, h - 22, 62, 19, 0xFF3C8CFF);
            g.text(mc.font, Component.literal(String.valueOf(s.sugar())), x + 2, h - 18, color);
            g.pose().pushMatrix();
            g.pose().translate(x + 2 + mc.font.width(String.valueOf(s.sugar())) + 3, h - 16);
            g.pose().scale(0.6F, 0.6F);
            g.text(mc.font, Component.literal("mg/dL"), 0, 0, 0xFFA0B0C0);
            g.pose().popMatrix();
            String arrow = band <= -1 ? "\u2193" : band >= 1 ? "\u2191" : "\u2192";
            g.text(mc.font, Component.literal(arrow), x + 50, h - 18, color);
        }
        if (s.armR() != 0 || s.armL() != 0 || s.legR() != 0 || s.legL() != 0) {
            casts(g, mc, s, now, x + (Me.has(Condition.DIABETES) ? 22 : 30), h - (Me.has(Condition.DIABETES) ? 56 : 36));
        }
    }

    /** A small body with the limbs in plaster in white, and how long they still need. */
    private static void casts(GuiGraphicsExtractor g, Minecraft mc, Symptoms s, long now, int x, int y) {
        int skin = 0xFF8A7060;
        int plaster = 0xFFF4F8FF;
        // head and body
        g.fill(x + 3, y, x + 7, y + 4, skin);
        g.fill(x + 3, y + 4, x + 7, y + 11, skin);
        // arms (right is on the left of the screen, as if facing you)
        g.fill(x, y + 4, x + 3, y + 11, s.broken(Symptoms.ARM_R, now) ? plaster : skin);
        g.fill(x + 7, y + 4, x + 10, y + 11, s.broken(Symptoms.ARM_L, now) ? plaster : skin);
        // legs
        g.fill(x + 3, y + 11, x + 5, y + 19, s.broken(Symptoms.LEG_R, now) ? plaster : skin);
        g.fill(x + 5, y + 11, x + 7, y + 19, s.broken(Symptoms.LEG_L, now) ? plaster : skin);
        long most = 0;
        for (int limb = 0; limb < 4; limb++) {
            most = Math.max(most, s.cast(limb) - now);
        }
        if (most > 0) {
            int seconds = (int) ((most + 19) / 20);
            g.text(mc.font, Component.literal(seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60), x + 13, y + 6, 0xFFE0E8F8);
        }
    }

    /** With Minecraft Letale the corner is taken by its guide: nothing to move here, but kept for the badges. */
    public static int top() {
        return LetaleClient.badgesTop();
    }
}
