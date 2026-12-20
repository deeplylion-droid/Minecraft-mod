package com.letale.client.hud;

import com.letale.Letale;
import com.letale.ModSounds;
import com.letale.data.Aim;
import com.letale.data.ModData;
import com.letale.effect.ModEffects;
import com.letale.item.ModItems;
import com.letale.item.SniperRifleItem;
import com.letale.mob.SniperGoal;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the illnesses and the dangers do to your eyes, drawn under the HUD and kept with F1: the black
 * veins of the infection creeping in from the edges with the heart, blood at the edges while you
 * bleed, the green glow and the static of the radiation, the crackle of a sky about to strike, the
 * red of the blood moon, the white of a lightning bolt or of the nuke, the red flash of a hit, and
 * the target on you when a sniper skeleton aims. On top (hidden with F1): the infection's countdown.
 */
public final class Overlays {
    private Overlays() {
    }

    private static final Identifier VEINS = Letale.id("textures/gui/veins.png");
    private static final Identifier BLOOD = Letale.id("textures/gui/blood.png");
    private static final Identifier RADIATION = Letale.id("textures/gui/radiation.png");
    private static final Identifier STATIC = Letale.id("textures/gui/static.png");
    private static final Identifier TARGET = Letale.id("textures/gui/crosshair_target.png");
    private static final Identifier ARROW = Letale.id("textures/gui/compass_arrow.png");
    private static final Identifier DANGER = Letale.id("textures/gui/danger.png");
    private static final Identifier SCOPE = Letale.id("textures/gui/rifle_scope.png");

    private static float white;
    private static float red;
    private static float nuke;
    private static int infectionTotal;
    private static long bloodMoonUntil;
    /** The sniper aiming at me: since when (game time), and where it is; -1 = nobody. */
    private static long aimedSince = -1;
    private static @Nullable Vec3 sniper;
    private static int heartTimer;

    public static void flash(float strength) {
        white = Math.max(white, strength);
    }

    public static void hurt(float strength) {
        red = Math.max(red, strength);
    }

    public static void nuke(float strength) {
        nuke = Math.max(nuke, strength);
    }

    public static void bloodMoon(long until) {
        bloodMoonUntil = until;
    }

    public static boolean bloodMoon(@Nullable ClientLevel level) {
        return level != null && bloodMoonUntil > level.getGameTime() && level.dimension() == net.minecraft.world.level.Level.OVERWORLD;
    }

    public static void reset() {
        white = red = nuke = 0.0F;
        infectionTotal = 0;
        bloodMoonUntil = 0;
        aimedSince = -1;
        sniper = null;
    }

    private static @Nullable MobEffectInstance effect(LocalPlayer p, Holder<MobEffect> e) {
        return p.getEffect(e);
    }

    public static void tick(Minecraft mc) {
        white *= 0.86F;
        red *= 0.8F;
        nuke *= 0.965F;
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        MobEffectInstance inf = effect(p, ModEffects.INFECTION);
        if (inf == null) {
            infectionTotal = 0;
        } else {
            infectionTotal = Math.max(infectionTotal, inf.getDuration());
            // the heart races as the end comes
            float k = 1.0F - (float) inf.getDuration() / Math.max(1, infectionTotal);
            int every = (int) Mth.lerp(k, 34.0F, 11.0F);
            if (++heartTimer >= every) {
                heartTimer = 0;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT, 0.25F + 0.45F * k, 1.0F + 0.15F * k));
            }
        }
        // a sniper skeleton with its laser on me?
        long since = -1;
        Vec3 from = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            Aim aim = e.getAttached(ModData.AIM);
            if (aim != null && aim.target() == p.getId()) {
                since = aim.since();
                from = e.getEyePosition();
                break;
            }
        }
        aimedSince = since;
        sniper = from;
    }

    /** True while the sniper rifle is up to the eye (the scope view). */
    public static boolean scoping(LocalPlayer p) {
        return p.isUsingItem() && p.getUseItem().is(ModItems.SNIPER_RIFLE);
    }

    // ------------------------------------------------------------------ under the HUD, kept with F1

    private static void full(GuiGraphicsExtractor g, Identifier tex, int size, float alpha, int r, int gr, int b) {
        if (alpha <= 0.01F) {
            return;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0.0F, 0.0F, g.guiWidth(), g.guiHeight(), size, size, size, size,
                ARGB.color((int) (255 * Mth.clamp(alpha, 0.0F, 1.0F)), r, gr, b));
    }

    public static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        float time = p.tickCount + partial;
        // the blood moon: everything a little red
        if (bloodMoon(mc.level)) {
            g.fill(0, 0, w, h, ARGB.color(40, 150, 0, 0));
            full(g, DANGER, 256, 0.55F, 120, 0, 0);
        }
        MobEffectInstance rad = effect(p, ModEffects.RADIATION);
        if (rad != null) {
            float a = 0.35F + 0.2F * rad.getAmplifier();
            full(g, RADIATION, 256, a * (0.85F + 0.15F * Mth.sin(time * 0.4F)), 255, 255, 255);
            staticNoise(g, time, 0.08F + 0.06F * rad.getAmplifier());
        }
        float gas = com.letale.client.fx.FxClient.inGas(mc);
        if (gas > 0.01F) {
            // inside the pocket of gas: a sickly green haze
            g.fill(0, 0, w, h, ARGB.color((int) (120 * gas), 120, 160, 40));
            full(g, DANGER, 256, 0.6F * gas, 90, 140, 20);
        }
        if (p.hasEffect(ModEffects.ELECTRIFIED)) {
            // the air crackles: static, and the screen goes a little blue
            g.fill(0, 0, w, h, ARGB.color(28, 60, 110, 255));
            staticNoise(g, time, 0.22F + 0.25F * Math.abs(Mth.sin(time * 1.7F)));
        }
        MobEffectInstance inf = effect(p, ModEffects.INFECTION);
        if (inf != null) {
            float k = 1.0F - (float) inf.getDuration() / Math.max(1, infectionTotal);
            float beat = (float) Math.pow(Math.max(0.0F, Mth.sin(time * Mth.lerp(k, 0.19F, 0.55F))), 6.0);
            full(g, VEINS, 256, 0.3F + 0.55F * k + 0.2F * beat, 255, 255, 255);
            if (inf.getDuration() < 300) {
                g.fill(0, 0, w, h, ARGB.color((int) (40 + 40 * beat), 40, 90, 10));
            }
        }
        if (p.hasEffect(ModEffects.BLEEDING)) {
            float beat = (float) Math.pow(Math.max(0.0F, Mth.sin(time * 0.33F)), 4.0);
            full(g, BLOOD, 256, 0.8F + 0.2F * beat, 255, 255, 255);
        }
        if (p.hasEffect(ModEffects.FEVER)) {
            // hot: the edges of the sight glow orange, slowly
            full(g, DANGER, 256, 0.32F + 0.12F * Mth.sin(time * 0.12F), 255, 120, 30);
        }
        if (p.hasEffect(ModEffects.FOOD_POISONING)) {
            full(g, RADIATION, 256, 0.2F + 0.08F * Mth.sin(time * 0.2F), 200, 255, 120);
        }
        // a sniper is aiming at me: a red target that closes in, and an arrow towards it
        if (aimedSince >= 0) {
            float k = Mth.clamp((mc.level.getGameTime() - aimedSince + partial) / SniperGoal.AIM_TICKS, 0.0F, 1.0F);
            float pulse = 0.6F + 0.4F * Mth.sin(time * (0.6F + k * 1.4F));
            int size = (int) Mth.lerp(k, 70.0F, 22.0F);
            g.blit(RenderPipelines.GUI_TEXTURED, TARGET, (w - size) / 2, (h - size) / 2, 0.0F, 0.0F, size, size, 32, 32, 32, 32,
                    ARGB.color((int) (230 * pulse), 255, 255, 255));
            full(g, DANGER, 256, 0.2F + 0.5F * k * pulse, 255, 25, 25);
            if (sniper != null) {
                arrowTo(g, p, sniper, partial, ARGB.color((int) (230 * pulse), 255, 40, 40));
            }
        }
        com.letale.client.illness.IllnessHud.draw(g, partial);
        if (red > 0.01F) {
            g.fill(0, 0, w, h, ARGB.color((int) (150 * Math.min(1.0F, red)), 190, 0, 0));
        }
        if (white > 0.01F) {
            g.fill(0, 0, w, h, ARGB.color((int) (255 * Math.min(1.0F, white)), 255, 255, 255));
        }
        if (nuke > 0.01F) {
            g.fill(0, 0, w, h, ARGB.color((int) (255 * Math.min(1.0F, nuke)), 255, 250, 225));
        }
    }

    private static void staticNoise(GuiGraphicsExtractor g, float time, float alpha) {
        // the tile jumps every frame: it looks alive
        int frame = (int) (time * 7.0F);
        float u = (frame * 37) % 128;
        float v = (frame * 71) % 128;
        g.blit(RenderPipelines.GUI_TEXTURED, STATIC, 0, 0, u, v, g.guiWidth(), g.guiHeight(), 128, 128,
                ARGB.color((int) (255 * Mth.clamp(alpha, 0.0F, 1.0F)), 255, 255, 255));
    }

    /** An arrow at the edge of the screen round the centre, pointing to where {@code at} is. */
    private static void arrowTo(GuiGraphicsExtractor g, LocalPlayer p, Vec3 at, float partial, int color) {
        Vec3 d = at.subtract(p.getEyePosition(partial));
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float rel = Mth.wrapDegrees(yaw - p.getViewYRot(partial)) * Mth.DEG_TO_RAD;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float r = Math.min(w, h) * 0.3F;
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F + Mth.sin(rel) * r, h / 2.0F - Mth.cos(rel) * r);
        g.pose().rotate(rel);
        g.blit(RenderPipelines.GUI_TEXTURED, ARROW, -8, -8, 0.0F, 0.0F, 16, 16, 32, 32, 32, 32, color);
        g.pose().popMatrix();
    }

    /**
     * The sniper rifle's scope, in place of vanilla's spyglass window: same size and the same zoom-in
     * ({@code scale} goes from 0.5 to 1.125), black all round.
     */
    public static void scope(GuiGraphicsExtractor g, float scale) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        int size = Mth.floor(Math.min(w, h) * scale);
        int left = (w - size) / 2;
        int top = (h - size) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, SCOPE, left, top, 0.0F, 0.0F, size, size, size, size);
        g.fill(RenderPipelines.GUI, 0, top + size, w, h, 0xFF000000);
        g.fill(RenderPipelines.GUI, 0, 0, w, top, 0xFF000000);
        g.fill(RenderPipelines.GUI, 0, top, left, top + size, 0xFF000000);
        g.fill(RenderPipelines.GUI, left + size, top, w, top + size, 0xFF000000);
    }

    // ------------------------------------------------------------------ on the HUD (hidden with F1)

    /** The infection's countdown above the hotbar; the scope's reticle while aiming the rifle. */
    public static void hud(GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || com.letale.client.run.DeathCinematic.playing() || com.letale.client.run.WakeUp.playing()) {
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float time = p.tickCount + delta.getGameTimeDeltaPartialTick(false);
        MobEffectInstance inf = effect(p, ModEffects.INFECTION);
        if (inf != null) {
            int s = (inf.getDuration() + 19) / 20;
            boolean end = inf.getDuration() < 300;
            Component c = Component.translatable(end ? "letale.hud.turning" : "letale.hud.infected", String.format("%d:%02d", s / 60, s % 60))
                    .withStyle(ChatFormatting.BOLD);
            float blink = end ? 0.55F + 0.45F * Mth.sin(time * 0.8F) : 1.0F;
            int color = end ? ARGB.color((int) (255 * blink), 230, 40, 30) : ARGB.color(255, 120, 220, 60);
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, h - 72.0F);
            g.pose().scale(1.5F, 1.5F);
            g.text(font, c, -font.width(c) / 2, 0, color, true);
            g.pose().popMatrix();
        }
        com.letale.client.illness.IllnessHud.hud(g, delta.getGameTimeDeltaPartialTick(false));
        if (scoping(p) && mc.options.getCameraType().isFirstPerson()) {
            // the reticle is in the scope; held still long enough, a red dot lights up in the middle
            boolean steady = p.getTicksUsingItem() >= SniperRifleItem.STEADY;
            int cx = w / 2;
            int cy = h / 2;
            if (steady) {
                float glow = 0.55F + 0.45F * Mth.sin(time * 0.5F);
                g.fill(cx - 2, cy - 2, cx + 2, cy + 2, ARGB.color((int) (90 * glow), 255, 30, 20));
                g.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFF2A1A);
            } else {
                Component c = Component.translatable("letale.hud.steady");
                g.text(font, c, (w - font.width(c)) / 2, cy + 34, 0xC0FFFFFF, true);
            }
        }
    }
}
