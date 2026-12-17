package com.prigioni.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.prigioni.net.Net;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Texts that rise from a point and fade ("+€ 1.500" over a prisoner locked in a cell, names, "+1 detenuto"). */
public final class Popups {
    private Popups() {
    }

    public static final float RISE = 1.1F;

    private record Popup(Vec3 at, Component text, int colour, int ticks, long start) {
    }

    private static final List<Popup> ACTIVE = new ArrayList<>();

    public static void receive(Net.Popup p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        String t = p.text();
        Component text = t.startsWith("@") ? Component.translatable(t.substring(1)) : Component.literal(t);
        if (ACTIVE.size() > 60) {
            ACTIVE.removeFirst();
        }
        ACTIVE.add(new Popup(new Vec3(p.x(), p.y(), p.z()), text, p.colour(), Math.max(10, p.ticks()), level.getGameTime()));
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            ACTIVE.clear();
            return;
        }
        long now = mc.level.getGameTime();
        for (Iterator<Popup> it = ACTIVE.iterator(); it.hasNext(); ) {
            Popup p = it.next();
            if (now - p.start > p.ticks || now < p.start) {
                it.remove();
            }
        }
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ACTIVE.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CameraRenderState camera = context.levelState().cameraRenderState;
        Vec3 cam = camera.pos;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        Font font = mc.font;
        long now = mc.level.getGameTime();
        for (Popup p : ACTIVE) {
            float age = now - p.start + partial;
            float k = Mth.clamp(age / p.ticks, 0.0F, 1.0F);
            // rises fast, then slows; pops in, fades at the end
            float rise = RISE * (1.0F - (1.0F - k) * (1.0F - k));
            Vec3 at = p.at.add(0.0, rise, 0.0);
            double dist = at.distanceTo(cam);
            if (dist > 64.0) {
                continue;
            }
            float pop = Math.min(1.0F, age / 3.0F);
            float fade = Mth.clamp((p.ticks - age) / 8.0F, 0.0F, 1.0F);
            int alpha = (int) (255 * Math.min(pop, fade));
            if (alpha < 8) {
                continue;
            }
            float s = 0.026F * (0.6F + 0.4F * pop) * (float) Math.max(1.0, dist / 10.0);
            poseStack.pushPose();
            poseStack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            poseStack.rotate(camera.orientation);
            poseStack.scale(s, -s, s);
            int colour = (alpha << 24) | (p.colour & 0xFFFFFF);
            int w = font.width(p.text);
            collector.submitText(poseStack, -w / 2.0F, -4.0F, p.text.getVisualOrderText(), true, Font.DisplayMode.SEE_THROUGH,
                    LightCoordsUtil.FULL_BRIGHT, colour, 0, 0);
            poseStack.popPose();
        }
    }

    public static void reset() {
        ACTIVE.clear();
    }
}
