package com.ascensore.client.fx;

import com.ascensore.client.lift.ClientLift;
import com.ascensore.client.people.PersonaRenderer;
import com.ascensore.client.people.PersonaState;
import com.ascensore.client.sound.Sounds;
import com.ascensore.config.Settings;
import com.ascensore.net.Net;
import com.ascensore.people.Kind;
import com.ascensore.people.Persona;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * It got in: the lights go out, there is a moment of silence, and then it is in your face. The view leaves the lift for a place where there is nothing at
 * all, and the monster jumps at it with its own animation, lit by a light that does not hold. Then black, and its name.
 */
public final class Scare {
    private Scare() {
    }

    /** Seconds of dark before it comes. */
    private static final float WAIT = 0.55F;
    /** Where the eyes are, from its feet, in the pixels of the model: the animations are made for this. */
    private static final double EYES_Y = 27.6;
    private static final double EYES_Z = 34.0;
    /** The empty place, above everything that is ever built. */
    private static final Vec3 NOWHERE = new Vec3(0.5, 180.0, 0.5);


    private static long at = -1L;
    private static Net.@Nullable Scare what;
    private static float strike;
    private static boolean screamed;
    private static @Nullable PersonaState state;

    public static void start(Net.Scare s) {
        at = System.nanoTime();
        what = s;
        screamed = false;
        Kind k = Kind.byId(s.kind());
        strike = k == null ? 0.0F : k.attack() / 20.0F;
        state = null;
        Sounds.stopAll();
        Sounds.ui("corrente_giu", 1.0F, 1.0F);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.closeContainer();
        }
    }

    public static void stop() {
        at = -1L;
        what = null;
        state = null;
    }

    /** Seconds since it began, or -1. */
    public static float time() {
        return at < 0L ? -1.0F : (System.nanoTime() - at) / 1.0E9F;
    }

    public static Net.@Nullable Scare what() {
        return what;
    }

    /** The view is in the empty place, with the monster or without. */
    public static boolean away() {
        float t = time();
        return t >= 0.0F && ClientLift.here() && t < WAIT + strike + 6.0F;
    }

    /** It is there. */
    public static boolean showing() {
        float t = time();
        return strike > 0.0F && t >= WAIT && t < WAIT + strike;
    }

    /** When the black comes back with the words. */
    public static float card() {
        return time() - WAIT - strike;
    }

    public static void tick() {
        if (what != null && !screamed && time() >= WAIT && strike > 0.0F) {
            screamed = true;
            Kind k = Kind.byId(what.kind());
            float v = (float) Settings.get().scareVolume;
            if (v > 0.0F) {
                Sounds.ui("spavento", 1.0F, v);
                Sounds.ui(k != null ? k.scream() : "urlo_mostro", 1.0F, v);
            }
        }
        if (what != null && time() > WAIT + strike + 12.0F) {
            stop();
        }
    }

    public static @Nullable Vec3 eyes() {
        return away() ? NOWHERE : null;
    }

    /** The light on it: strong, then it fails for an instant, never twice the same. */
    public static float light() {
        float t = time() - WAIT;
        int step = (int) (t * 24.0F);
        int h = Math.floorMod(step * 7919 + 13, 11);
        float flash = t < 0.09F ? 1.5F : h == 0 ? 0.12F : h < 3 ? 0.65F : 1.15F;
        return flash;
    }

    /** How hard the view shakes, in degrees. */
    public static float shake() {
        float t = time() - WAIT;
        return Mth.clamp((t - 0.12F) * 6.0F, 0.0F, 1.0F) * 3.2F;
    }

    /** The field of view closes on it as it comes. */
    public static float fov() {
        float t = (time() - WAIT) / Math.max(0.1F, strike);
        return 1.0F - 0.10F * Mth.clamp(t * 1.6F, 0.0F, 1.0F);
    }

    public static void submit(LevelRenderContext context) {
        if (!showing() || what == null) {
            return;
        }
        if (state == null) {
            state = new PersonaState();
            state.act = Persona.STRIKE;
            state.seed = 3;
            PersonaRenderer.dress(state, what.kind(), what.skin());
        }
        if (state.monster == null) {
            return;
        }
        float t = time() - WAIT;
        state.actAge = t * 20.0F;
        state.ageInTicks = t * 20.0F;
        Vec3 cam = context.levelState().cameraRenderState.pos;
        PoseStack ps = context.poseStack();
        ps.pushPose();
        // in front of the eyes, looking at them (towards -z)
        double px = 0.9375 / 16.0;
        ps.translate(NOWHERE.x - cam.x, NOWHERE.y - cam.y - EYES_Y * px, NOWHERE.z - cam.z + EYES_Z * px);
        PersonaRenderer.draw(state, ps, context.submitNodeCollector(), LightCoordsUtil.FULL_BRIGHT, 0, null);
        ps.popPose();
    }
}
