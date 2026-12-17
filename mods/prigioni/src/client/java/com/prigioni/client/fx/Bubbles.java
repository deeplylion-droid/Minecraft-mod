package com.prigioni.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.prigioni.net.Net;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Speech bubbles above the heads (prisoners, guards, Tonino, the bandits, the super criminals): a paper balloon
 * with a tail, the words typed out a few letters at a time. Style 0 talks, 1 shouts (big, red), 2 whispers
 * (small, grey-blue). Drawn in the world, turned to the camera.
 */
public final class Bubbles {
    private Bubbles() {
    }

    private static final int WIDTH = 140;
    private static final float LETTERS_PER_TICK = 1.8F;

    private record Look(int paper, int edge, int ink, float scale, boolean bold, boolean italic) {
    }

    private static final Look[] LOOKS = {
            new Look(0xFFF6EBD0, 0xFF4A3420, 0xFF2E2014, 1.0F, false, false),
            new Look(0xFFFFFFFF, 0xFFD01818, 0xFFD01818, 1.3F, true, false),
            new Look(0xFFDDE6F0, 0xFF5A6A80, 0xFF3A4658, 0.85F, false, true),
    };

    private static final class Bubble {
        final String plain;
        final long start;
        final int ticks;
        final Look look;

        Bubble(Component text, long start, int ticks, Look look) {
            this.plain = text.getString();
            this.start = start;
            this.ticks = ticks;
            this.look = look;
        }
    }

    private static final Map<Integer, Bubble> ACTIVE = new HashMap<>();

    public static void receive(Net.Bubble p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Object[] args = new Object[p.args().size()];
        for (int i = 0; i < args.length; i++) {
            String a = p.args().get(i);
            args[i] = a.startsWith("@") ? Component.translatable(a.substring(1)) : a;
        }
        Look look = LOOKS[Math.max(0, Math.min(LOOKS.length - 1, p.style()))];
        Component text = p.key().startsWith("#") ? Component.literal(p.key().substring(1)) : Component.translatable(p.key(), args);
        ACTIVE.put(p.entity(), new Bubble(text, level.getGameTime(), Math.max(20, p.ticks()), look));
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            ACTIVE.clear();
            return;
        }
        long now = level.getGameTime();
        for (Iterator<Map.Entry<Integer, Bubble>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Bubble> en = it.next();
            long age = now - en.getValue().start;
            if (age > en.getValue().ticks || age < 0 || level.getEntity(en.getKey()) == null) {
                it.remove();
            }
        }
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || ACTIVE.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CameraRenderState camera = context.levelState().cameraRenderState;
        Vec3 cam = camera.pos;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        Font font = mc.font;
        for (Map.Entry<Integer, Bubble> en : ACTIVE.entrySet()) {
            Entity e = level.getEntity(en.getKey());
            Bubble b = en.getValue();
            if (e == null || e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
                continue;
            }
            Vec3 pos = e.getPosition(partial);
            double dist = pos.distanceToSqr(cam);
            if (dist > 48.0 * 48.0) {
                continue;
            }
            float age = level.getGameTime() - b.start + partial;
            Look look = b.look;
            int shown = Math.min(b.plain.length(), Math.max(1, (int) (age * LETTERS_PER_TICK)));
            Style style = Style.EMPTY.withBold(look.bold).withItalic(look.italic);
            List<FormattedCharSequence> all = font.split(Component.literal(b.plain).withStyle(style), WIDTH);
            int w = 0;
            for (FormattedCharSequence l : all) {
                w = Math.max(w, font.width(l));
            }
            int h = all.size() * 10 - 1;
            List<FormattedCharSequence> lines = font.split(Component.literal(b.plain.substring(0, shown)).withStyle(style), WIDTH);
            float in = Math.min(1.0F, age / 4.0F);
            float out = Math.min(1.0F, (b.ticks - age) / 5.0F);
            float k = Math.max(0.0F, Math.min(in, out));
            float pop = k * (1.0F + 0.15F * (float) Math.sin(Math.min(1.0F, age / 6.0F) * Math.PI));
            float s = 0.021F * look.scale * pop * (float) Math.max(1.0, Math.sqrt(dist) / 9.0);
            if (s <= 0.0F) {
                continue;
            }
            // over a name tag (the nicknames, the bosses, the players) a little higher
            double top = e.getBbHeight() + (e.isCustomNameVisible() || e instanceof net.minecraft.world.entity.player.Player ? 0.4 : 0.0);
            poseStack.pushPose();
            poseStack.translate(pos.x - cam.x, pos.y - cam.y + top + 0.5 + all.size() * 0.11 * look.scale, pos.z - cam.z);
            poseStack.rotate(camera.orientation);
            poseStack.scale(s, -s, s);
            int light = LightCoordsUtil.FULL_BRIGHT;
            float x0 = -w / 2.0F - 6.0F, x1 = w / 2.0F + 6.0F, y0 = -h - 5.0F, y1 = 5.0F;
            panel(poseStack, collector, x0 - 1.0F, y0 - 1.0F, x1 + 1.0F, y1 + 1.0F, look.edge, light);
            tail(poseStack, collector, y1 + 1.0F, 1.0F, look.edge, light);
            poseStack.translate(0.0F, 0.0F, 0.4F);
            panel(poseStack, collector, x0, y0, x1, y1, look.paper, light);
            tail(poseStack, collector, y1 - 0.5F, 0.0F, look.paper, light);
            poseStack.translate(0.0F, 0.0F, 0.4F);
            float y = -h;
            for (FormattedCharSequence line : lines) {
                collector.submitText(poseStack, -w / 2.0F, y, line, false, Font.DisplayMode.NORMAL, light, look.ink, 0, 0);
                y += 10.0F;
            }
            poseStack.popPose();
        }
    }

    private static void panel(PoseStack poseStack, SubmitNodeCollector collector, float x0, float y0, float x1, float y1, int color, int light) {
        collector.submitTextBackground(poseStack, x0 + 2.0F, y0, x1 - 2.0F, y1, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x0, y0 + 2.0F, x0 + 2.0F, y1 - 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x1 - 2.0F, y0 + 2.0F, x1, y1 - 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x0 + 1.0F, y0 + 1.0F, x0 + 2.0F, y0 + 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x1 - 2.0F, y0 + 1.0F, x1 - 1.0F, y0 + 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x0 + 1.0F, y1 - 2.0F, x0 + 2.0F, y1 - 1.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x1 - 2.0F, y1 - 2.0F, x1 - 1.0F, y1 - 1.0F, color, Font.DisplayMode.NORMAL, light);
    }

    private static void tail(PoseStack poseStack, SubmitNodeCollector collector, float y, float grow, int color, int light) {
        for (int i = 0; i < 4; i++) {
            float half = 4.0F - i + grow;
            collector.submitTextBackground(poseStack, -half, y + i * 1.5F, half, y + (i + 1) * 1.5F + (i == 3 ? grow : 0.0F), color,
                    Font.DisplayMode.NORMAL, light);
        }
    }

    public static void reset() {
        ACTIVE.clear();
    }
}
