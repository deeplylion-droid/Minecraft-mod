package com.letale.client.run;

import com.letale.Letale;
import com.letale.ModSounds;
import com.letale.client.fx.Shake;
import com.letale.net.Net;
import com.letale.run.Clock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * Somebody died: for everybody the world goes grey and red, the camera leaves the body and flies to
 * look at the corpse from above (who died sees it rise out of their own body), the name of the dead
 * and what killed them, how long the attempt lasted, the record; then black. Meanwhile the server
 * moves the world on, and the eyes open again in {@link WakeUp}.
 */
public final class DeathCinematic {
    private DeathCinematic() {
    }

    /** Seconds of the cinematic (= Runs.DYING_TICKS); black after it until the wake up. */
    public static final float LENGTH = 7.5F;
    private static final float FLY = 1.8F;
    private static final Identifier CRACKS = Letale.id("textures/gui/cracks.png");

    private static long startMs = -1;
    private static Net.@Nullable Death death;
    private static final List<String> OTHERS = new ArrayList<>();
    private static @Nullable Vec3 corpse;
    private static Vec3 from = Vec3.ZERO;
    private static float fromYaw;
    private static float fromPitch;
    private static float orbit0;
    private static boolean victim;
    private static boolean flying;
    private static int played;

    public static void start(Net.Death d) {
        Minecraft mc = Minecraft.getInstance();
        if (d.extra() && death != null && playing()) {
            OTHERS.add(d.name());
            return;
        }
        startMs = System.currentTimeMillis();
        death = d;
        OTHERS.clear();
        played = 0;
        Entity e = mc.level == null ? null : mc.level.getEntity(d.victim());
        corpse = e == null ? null : e.position();
        victim = mc.player != null && d.victim() == mc.player.getId();
        Camera cam = mc.gameRenderer.mainCamera();
        from = cam.position();
        fromYaw = cam.yRot();
        fromPitch = cam.xRot();
        flying = corpse != null && from.distanceTo(corpse) < 96.0;
        if (corpse != null) {
            Vec3 rel = from.subtract(corpse);
            orbit0 = rel.horizontalDistanceSqr() < 0.01 ? (float) Math.toRadians(fromYaw + 90.0F) : (float) Math.atan2(rel.z, rel.x);
        }
        mc.getMusicManager().stopPlaying();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.DEATH_HIT, 1.0F, 0.85F));
        Shake.kick(victim ? 1.6F : 0.7F);
        if (mc.player != null) {
            mc.player.closeContainer();
        }
    }

    public static float time() {
        return startMs < 0 ? -1.0F : (System.currentTimeMillis() - startMs) / 1000.0F;
    }

    /** True from the death until the eyes open again (or a few seconds of black if they never do). */
    public static boolean playing() {
        float t = time();
        return t >= 0.0F && t < LENGTH + 4.0F;
    }

    /** The grey and red world. */
    public static boolean grey() {
        float t = time();
        return t >= 0.08F && t < LENGTH + 4.0F;
    }

    public static void stop() {
        startMs = -1;
        death = null;
        OTHERS.clear();
    }

    public static void tick(Minecraft mc) {
        float t = time();
        if (t < 0.0F) {
            return;
        }
        if (t >= LENGTH + 4.0F) {
            stop();
            return;
        }
        if (death != null && mc.level != null) {
            Entity e = mc.level.getEntity(death.victim());
            if (e != null) {
                corpse = e.position();
            }
        }
        if (played == 0 && t >= 0.45F) {
            played = 1;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.FLATLINE, 0.9F, 1.0F));
        }
    }

    private static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** Where the camera of the cinematic is: x y z yaw pitch, or null to leave the camera alone. */
    public static double @Nullable [] camera(float partial) {
        float t = time();
        Minecraft mc = Minecraft.getInstance();
        if (t < 0.0F || !flying || corpse == null || mc.level == null || t > LENGTH + 0.2F) {
            return null;
        }
        float k = smooth(t / FLY);
        float spin = orbit0 + t * 0.22F;
        double radius = victim ? Mth.lerp(k, 0.3F, 4.2F) : 4.6;
        double height = victim ? Mth.lerp(smooth(t / 3.0F), 1.6F, 5.2F) : 3.6 + t * 0.12;
        Vec3 look = corpse.add(0.0, 0.35, 0.0);
        Vec3 want = new Vec3(corpse.x + Math.cos(spin) * radius, corpse.y + height, corpse.z + Math.sin(spin) * radius);
        // never inside a wall: from the body up to where we want to be, stop before the first block
        Vec3 start = corpse.add(0.0, 1.2, 0.0);
        HitResult hit = mc.level.clip(new ClipContext(start, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3 d = want.subtract(start);
            double len = d.length();
            double keep = Math.max(0.0, start.distanceTo(hit.getLocation()) - 0.35);
            want = len < 1.0E-4 ? start : start.add(d.scale(keep / len));
        }
        Vec3 pos = victim ? want : from.lerp(want, k);
        Vec3 dir = look.subtract(pos);
        float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(dir.y, Math.sqrt(dir.x * dir.x + dir.z * dir.z)) * Mth.RAD_TO_DEG);
        if (!victim) {
            yaw = Mth.rotLerp(k, fromYaw, yaw);
            pitch = Mth.lerp(k, fromPitch, pitch);
        }
        return new double[]{pos.x, pos.y, pos.z, yaw, pitch};
    }

    private static float fade(float t, float in, float full, float out, float end) {
        if (t <= in || t >= end) {
            return 0.0F;
        }
        if (t < full) {
            return (t - in) / (full - in);
        }
        return t > out ? 1.0F - (t - out) / (end - out) : 1.0F;
    }

    public static void draw(GuiGraphicsExtractor g) {
        float t = time();
        if (t < 0.0F || death == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        // the blow: a red flash
        float flash = Math.max(0.0F, 1.0F - t / 0.5F);
        if (flash > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color((int) (190 * flash), 200, 10, 10));
        }
        // who died: the glass of the eyes cracks
        if (victim) {
            float a = Mth.clamp(t * 5.0F, 0.0F, 1.0F) * (1.0F - fade(t, 5.6F, 6.6F, 99.0F, 100.0F));
            g.blit(RenderPipelines.GUI_TEXTURED, CRACKS, 0, 0, 0.0F, 0.0F, w, h, 256, 256, 256, 256, ARGB.color((int) (230 * a), 255, 255, 255));
        }
        float dark = Mth.clamp((t - 5.8F) / 1.5F, 0.0F, 1.0F);
        // the name of the dead, big and red, coming down onto the screen
        float title = Mth.clamp((t - 0.7F) / 0.35F, 0.0F, 1.0F) * (1.0F - dark);
        if (title > 0.0F) {
            Component name = Component.translatable("letale.death.title", death.name().toUpperCase()).withStyle(ChatFormatting.BOLD);
            float scale = Mth.lerp(smooth(title), 6.0F, Math.min(4.0F, w / (float) Math.max(60, font.width(name)) * 0.8F));
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, h * 0.30F);
            g.pose().scale(scale, scale);
            g.text(font, name, -font.width(name) / 2, -4, ARGB.color((int) (255 * title), 215, 18, 18), true);
            g.pose().popMatrix();
            int y = (int) (h * 0.30F) + (int) (scale * 6) + 4;
            for (String other : OTHERS) {
                Component c = Component.translatable("letale.death.also", other.toUpperCase()).withStyle(ChatFormatting.BOLD);
                g.pose().pushMatrix();
                g.pose().translate(w / 2.0F, y);
                g.pose().scale(2.0F, 2.0F);
                g.text(font, c, -font.width(c) / 2, 0, ARGB.color((int) (255 * title), 200, 40, 40), true);
                g.pose().popMatrix();
                y += 22;
            }
        }
        // what killed them
        float cause = Mth.clamp((t - 1.4F) / 0.5F, 0.0F, 1.0F) * (1.0F - dark);
        int y = (int) (h * 0.52F);
        if (cause > 0.02F) {
            Component c = death.cause();
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, y);
            g.pose().scale(1.5F, 1.5F);
            g.text(font, c, -font.width(c) / 2, 0, ARGB.color((int) (255 * cause), 235, 225, 225), true);
            g.pose().popMatrix();
        }
        // how long it lasted
        float stats = Mth.clamp((t - 2.4F) / 0.5F, 0.0F, 1.0F) * (1.0F - dark);
        if (stats > 0.02F) {
            Component s = Component.translatable("letale.death.stats", death.attempt(), Clock.format(death.survived()), Clock.format(death.best()));
            g.text(font, s, (w - font.width(s)) / 2, y + 22, ARGB.color((int) (255 * stats), 200, 200, 200), true);
            Component d = Component.translatable("letale.death.deaths", death.deaths());
            g.text(font, d, (w - font.width(d)) / 2, y + 34, ARGB.color((int) (255 * stats), 170, 120, 120), true);
        }
        float again = fade(t, 4.4F, 5.0F, 99.0F, 100.0F) * (1.0F - dark);
        if (again > 0.02F) {
            Component a = Component.translatable("letale.death.again").withStyle(ChatFormatting.ITALIC);
            g.text(font, a, (w - font.width(a)) / 2, (int) (h * 0.82F), ARGB.color((int) (255 * again), 160, 150, 150), true);
        }
        if (dark > 0.0F) {
            g.fill(0, 0, w, h, ARGB.color((int) (255 * dark), 0, 0, 0));
        }
    }
}
