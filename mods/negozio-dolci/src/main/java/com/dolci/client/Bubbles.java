package com.dolci.client;

import com.dolci.network.Net;
import com.dolci.npc.BubbleStyle;
import com.dolci.npc.Customer;
import com.dolci.registry.ModSounds;
import com.dolci.sweet.Effects;
import com.dolci.sweet.Sweet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Comic speech bubbles over villagers and customers: they pop up with a little bounce, the words appear as
 * if typed, and they fade away. One bubble per entity (a new one replaces the old).
 */
public final class Bubbles {
    /** Fill, outline and text colours per style (see {@link BubbleStyle}). */
    private static final int[][] COLORS = {
        {0xFFFFFF, 0x1E1E1E, 0x262626}, // normal
        {0xFFF2A8, 0xD9480F, 0x8A2A00}, // shout
        {0xDDF7C8, 0x3E7D1C, 0x24510C}, // sick
        {0xFFD9EA, 0xD0306A, 0x8E1846}, // love
        {0x2E2E36, 0x0E0E10, 0xF2F2F2}, // thief
        {0xFFE68A, 0xA0720A, 0x5A3A00}, // rich
        {0xE6EEF7, 0x22345A, 0x1C2D50}, // official
    };
    private static final int WRAP = 132;
    private static final float SCALE = 0.025F;

    private record Bubble(String text, List<String> lines, int ticks, int style, long start) {
    }

    private static final Int2ObjectMap<Bubble> BUBBLES = new Int2ObjectOpenHashMap<>();

    private Bubbles() {
    }

    public static void add(Net.Bubble msg) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || msg.text().isBlank()) {
            return;
        }
        int style = Mth.clamp(msg.style(), 0, COLORS.length - 1);
        // long enough to be read in the video: 2 seconds plus a tenth of a second per letter (at most 10 seconds)
        int readable = Math.min(200, 40 + 2 * msg.text().length());
        BUBBLES.put(msg.entity(), new Bubble(msg.text(), wrap(mc.font, msg.text()), Math.max(readable, msg.ticks()), style, level.getGameTime()));
        Entity e = level.getEntity(msg.entity());
        if (e != null) {
            level.playLocalSound(e.getX(), e.getY() + e.getBbHeight(), e.getZ(), ModSounds.BUBBLE.get(), SoundSource.NEUTRAL, 0.35F,
                    0.9F + level.random.nextFloat() * 0.2F, false);
        }
    }

    private static List<String> wrap(Font font, String text) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (font.width(candidate) > WRAP && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines.size() > 5 ? lines.subList(0, 5) : lines;
    }

    public static void clear() {
        BUBBLES.clear();
    }

    public static void tick(ClientLevel level) {
        long now = level.getGameTime();
        BUBBLES.int2ObjectEntrySet().removeIf(e -> now - e.getValue().start() > e.getValue().ticks() || level.getEntity(e.getIntKey()) == null
                && now - e.getValue().start() > 5);
    }

    public static void render(PoseStack pose, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        // also with F1: the bubbles are the scene's lines, and the episode is filmed with the HUD hidden
        if (level == null || BUBBLES.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 cam = camera.getPosition();
        long now = level.getGameTime();
        for (Int2ObjectMap.Entry<Bubble> entry : BUBBLES.int2ObjectEntrySet()) {
            Entity e = level.getEntity(entry.getIntKey());
            if (e == null || e.isInvisible()) {
                continue;
            }
            Bubble b = entry.getValue();
            double x = Mth.lerp(partial, e.xo, e.getX());
            double y = Mth.lerp(partial, e.yo, e.getY()) + top(e, partial);
            double z = Mth.lerp(partial, e.zo, e.getZ());
            if (cam.distanceToSqr(x, y, z) > 48 * 48) {
                continue;
            }
            float age = now - b.start() + partial;
            draw(pose, buffers, mc.font, camera, x - cam.x, y - cam.y, z - cam.z, b, age);
        }
        buffers.endBatch();
    }

    /** Height of the bubble's tail above the feet: over the head and the name. */
    private static double top(Entity e, float partial) {
        double h = e.getBbHeight();
        Effects.Active a = Effects.get(e);
        if (a != null && a.sweet() == Sweet.BALLOON) {
            h *= 1.0 + 0.45 * EffectRender.inflation(ClientEffects.age(e, a, partial));
        }
        boolean named = e.hasCustomName() && e.isCustomNameVisible() || e instanceof Customer;
        if (e instanceof Customer c && c.state() == Customer.State.VENDOR) {
            // the rival stands behind his stall: over the sign (2.75 blocks up), even seen from the shop's door
            return h + 1.5;
        }
        return h + (named ? 0.75 : 0.45);
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, Font font, Camera camera, double dx, double dy, double dz, Bubble b,
            float age) {
        int[] c = COLORS[b.style()];
        float pop = age < 7 ? elastic(age / 7.0F) : 1.0F;
        float alpha = Mth.clamp((b.ticks() - age) / 8.0F, 0.0F, 1.0F);
        if (alpha <= 0.01F || pop <= 0.01F) {
            return;
        }
        int width = 0;
        for (String l : b.lines()) {
            width = Math.max(width, font.width(l));
        }
        int lineH = 10;
        float w = width + 12;
        float h = b.lines().size() * lineH + 8;
        pose.pushPose();
        pose.translate(dx, dy, dz);
        pose.mulPose(camera.rotation());
        float wobble = b.style() == BubbleStyle.SICK ? Mth.sin(age * 0.3F) * 0.06F : b.style() == BubbleStyle.SHOUT ? Mth.sin(age * 1.7F) * 0.02F : 0.0F;
        pose.mulPose(com.mojang.math.Axis.ZP.rotation(wobble));
        pose.scale(-SCALE * pop, -SCALE * pop, SCALE * pop);
        Matrix4f m = pose.last().pose();
        int light = LightTexture.FULL_BRIGHT;
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        int a = (int) (alpha * 255);
        float x0 = -w / 2;
        float y0 = -h - 5;
        float x1 = w / 2;
        float y1 = -5;
        int border = b.style() == BubbleStyle.SHOUT ? 2 : 1;
        // outline (one pixel bigger all round), then the fill, slightly closer to the camera
        roundRect(vc, m, x0 - border, y0 - border, x1 + border, y1 + border, 0.0F, c[1], a, light);
        tail(vc, m, -3 - border - 1, y1, 3 + border + 1, y1 + 5 + border + 1, 0.0F, c[1], a, light);
        roundRect(vc, m, x0, y0, x1, y1, -0.6F, c[0], a, light);
        tail(vc, m, -3, y1 - 0.5F, 3, y1 + 5, -0.6F, c[0], a, light);
        // the words, typed
        int shown = (int) Math.min(b.text().length(), Math.max(0, age - 2) * 2.2F + 1);
        int count = 0;
        pose.translate(0, 0, -1.2F);
        Matrix4f mt = pose.last().pose();
        int textColor = (a << 24) | c[2];
        for (int i = 0; i < b.lines().size(); i++) {
            String line = b.lines().get(i);
            int left = shown - count;
            count += line.length() + 1;
            if (left <= 0) {
                break;
            }
            String part = left >= line.length() ? line : line.substring(0, left);
            float tx = -font.width(line) / 2.0F;
            float ty = y0 + 4 + i * lineH;
            font.drawInBatch(part, tx, ty, textColor, false, mt, buffers, Font.DisplayMode.NORMAL, 0, light);
        }
        pose.popPose();
    }

    private static float elastic(float t) {
        if (t >= 1.0F) {
            return 1.0F;
        }
        return (float) (1.0 + Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)));
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int rgb, int a, int light) {
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int bl = rgb & 255;
        vc.vertex(m, x0, y0, z).color(r, g, bl, a).uv2(light).endVertex();
        vc.vertex(m, x0, y1, z).color(r, g, bl, a).uv2(light).endVertex();
        vc.vertex(m, x1, y1, z).color(r, g, bl, a).uv2(light).endVertex();
        vc.vertex(m, x1, y0, z).color(r, g, bl, a).uv2(light).endVertex();
    }

    /** A rectangle with the corners cut by two pixels. */
    private static void roundRect(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int rgb, int a, int light) {
        quad(vc, m, x0 + 2, y0, x1 - 2, y1, z, rgb, a, light);
        quad(vc, m, x0, y0 + 2, x0 + 2, y1 - 2, z, rgb, a, light);
        quad(vc, m, x1 - 2, y0 + 2, x1, y1 - 2, z, rgb, a, light);
        quad(vc, m, x0 + 1, y0 + 1, x0 + 2, y0 + 2, z, rgb, a, light);
        quad(vc, m, x1 - 2, y0 + 1, x1 - 1, y0 + 2, z, rgb, a, light);
        quad(vc, m, x0 + 1, y1 - 2, x0 + 2, y1 - 1, z, rgb, a, light);
        quad(vc, m, x1 - 2, y1 - 2, x1 - 1, y1 - 1, z, rgb, a, light);
    }

    /** The little pointed tail under the bubble (a triangle as a quad with two equal corners). */
    private static void tail(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int rgb, int a, int light) {
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int bl = rgb & 255;
        float cx = (x0 + x1) / 2 - 2;
        vc.vertex(m, x0, y0, z).color(r, g, bl, a).uv2(light).endVertex();
        vc.vertex(m, cx, y1, z).color(r, g, bl, a).uv2(light).endVertex();
        vc.vertex(m, cx, y1, z).color(r, g, bl, a).uv2(light).endVertex();
        vc.vertex(m, x1, y0, z).color(r, g, bl, a).uv2(light).endVertex();
    }
}
