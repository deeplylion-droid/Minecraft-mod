package com.naufraghi.client.tobia;

import com.naufraghi.Naufraghi;
import com.naufraghi.tobia.Signs;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.naufraghi.ModSounds;
import com.naufraghi.net.Net;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Speech bubbles above an entity's head (Tobia): a cream paper balloon with a tail, the words typed
 * out a few letters at a time while he mumbles them. Drawn in the world, turned to the camera, so
 * everybody around sees who is talking.
 */
public final class Bubbles {
    private Bubbles() {
    }

    private static final int PAPER = 0xFFF6EBD0;
    private static final int EDGE = 0xFF4A3420;
    private static final int INK = 0xFF2E2014;
    private static final int WIDTH = 150;
    private static final float LETTERS_PER_TICK = 1.6F;

    /** Pictograms come out one every this many ticks. */
    private static final float SIGNS_PER_TICK = 0.5F;
    private static final FontDescription SIGN_FONT = new FontDescription.Resource(Naufraghi.id("signs"));

    private static final class Bubble {
        final String text;
        final long start;
        final int ticks;
        /** Pictograms (Tobia does not talk): {@link #text} is glyphs and numbers, rows split by '\n'. */
        final boolean signs;
        int voiced;

        Bubble(String text, long start, int ticks, boolean signs) {
            this.text = text;
            this.start = start;
            this.ticks = ticks;
            this.signs = signs;
        }

        float rate() {
            return this.signs ? SIGNS_PER_TICK : LETTERS_PER_TICK;
        }
    }

    /** A row of pictograms: the glyphs in their own colours, numbers and the rest in ink. */
    private static Component signRow(String row) {
        MutableComponent c = Component.empty();
        StringBuilder plain = new StringBuilder();
        for (int i = 0; i < row.length(); i++) {
            char ch = row.charAt(i);
            if (Signs.glyph(ch)) {
                if (!plain.isEmpty()) {
                    c.append(Component.literal(plain.toString()).withStyle(Style.EMPTY.withColor(INK & 0xFFFFFF)));
                    plain.setLength(0);
                }
                c.append(Component.literal(String.valueOf(ch)).withStyle(Style.EMPTY.withFont(SIGN_FONT).withColor(0xFFFFFF)));
            } else {
                plain.append(ch);
            }
        }
        if (!plain.isEmpty()) {
            c.append(Component.literal(plain.toString()).withStyle(Style.EMPTY.withColor(INK & 0xFFFFFF)));
        }
        return c;
    }

    private static final Map<Integer, Bubble> ACTIVE = new HashMap<>();

    public static void receive(Net.Bubble p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (Signs.KEY.equals(p.key())) {
            ACTIVE.put(p.entity(), new Bubble(p.args().isEmpty() ? "?" : p.args().get(0), mc.level.getGameTime(), p.ticks(), true));
            return;
        }
        Object[] args = new Object[p.args().size()];
        for (int i = 0; i < args.length; i++) {
            String a = p.args().get(i);
            args[i] = a.startsWith("@") ? Component.translatable(a.substring(1)) : a;
        }
        Component text = Component.translatable(p.key(), args);
        ACTIVE.put(p.entity(), new Bubble(text.getString(), mc.level.getGameTime(), p.ticks(), false));
        if (p.chat()) {
            Entity e = mc.level.getEntity(p.entity());
            Component who = e != null ? e.getName() : Component.translatable("entity.naufraghi.tobia");
            mc.gui.hud.getChat().addClientSystemMessage(Component.translatable("naufraghi.bubble.chat", who, text));
        }
    }

    /** True while this entity has words above its head (its mouth moves). */
    public static boolean talking(int entity) {
        Minecraft mc = Minecraft.getInstance();
        Bubble b = ACTIVE.get(entity);
        return b != null && !b.signs && mc.level != null && (mc.level.getGameTime() - b.start) * LETTERS_PER_TICK < b.text.length();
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
            Bubble b = en.getValue();
            long age = now - b.start;
            Entity e = level.getEntity(en.getKey());
            if (age > b.ticks || age < 0 || e == null) {
                it.remove();
                continue;
            }
            if (b.signs) {
                // each pictogram lands with a soft scratch of charcoal
                int shownSigns = Math.min(b.text.length(), (int) (age * SIGNS_PER_TICK) + 1);
                if (shownSigns > b.voiced && shownSigns <= b.text.length()) {
                    b.voiced = shownSigns;
                    char c = b.text.charAt(shownSigns - 1);
                    if (Signs.glyph(c)) {
                        level.playLocalSound(e.getX(), e.getY() + 1.8, e.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 0.25F,
                                1.5F + (shownSigns % 4) * 0.1F, false);
                    }
                }
                continue;
            }
            // the mumbling: a syllable every few letters while the words come out
            int shown = Math.min(b.text.length(), (int) (age * LETTERS_PER_TICK));
            if (shown < b.text.length() && shown - b.voiced >= 4) {
                b.voiced = shown;
                char c = b.text.charAt(Math.max(0, shown - 1));
                if (c != ' ' && c != '.' && c != ',') {
                    level.playLocalSound(e.getX(), e.getY() + 1.5, e.getZ(), ModSounds.TOBIA_TALK, SoundSource.NEUTRAL, 0.8F,
                            0.86F + ((c * 31 + shown) % 9) * 0.04F, false);
                }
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
            if (e == null) {
                continue;
            }
            Vec3 pos = e.getPosition(partial);
            double dist = pos.distanceToSqr(cam);
            if (dist > 48.0 * 48.0) {
                continue;
            }
            float age = level.getGameTime() - b.start + partial;
            if (b.signs) {
                submitSigns(poseStack, collector, font, e, b, pos, cam, camera, dist, age, partial);
                continue;
            }
            int shown = Math.min(b.text.length(), Math.max(1, (int) (age * LETTERS_PER_TICK)));
            // the balloon keeps the size of the whole text; the letters fill it
            List<FormattedCharSequence> all = font.split(Component.literal(b.text), WIDTH);
            int w = 0;
            for (FormattedCharSequence l : all) {
                w = Math.max(w, font.width(l));
            }
            int h = all.size() * 10 - 1;
            List<FormattedCharSequence> lines = font.split(Component.literal(b.text.substring(0, shown)), WIDTH);
            // pop in, fade out at the end
            float in = Math.min(1.0F, age / 4.0F);
            float out = Math.min(1.0F, (b.ticks - age) / 5.0F);
            float k = Math.max(0.0F, Math.min(in, out));
            float pop = k * (1.0F + 0.15F * (float) Math.sin(Math.min(1.0F, age / 6.0F) * Math.PI));
            float s = 0.021F * pop * (float) Math.max(1.0, Math.sqrt(dist) / 9.0);
            if (s <= 0.0F) {
                continue;
            }
            poseStack.pushPose();
            // above his head, wherever it is: he is 2 blocks tall standing, 1.4 sitting
            double top = e instanceof com.naufraghi.entity.Tobia tobia ? Mth.lerp(Mth.lerp(partial, tobia.sitO, tobia.sit), 2.0, 1.42) : e.getBbHeight();
            poseStack.translate(pos.x - cam.x, pos.y - cam.y + top + 0.5 + all.size() * 0.11, pos.z - cam.z);
            poseStack.rotate(camera.orientation);
            poseStack.scale(s, -s, s);
            int light = LightCoordsUtil.FULL_BRIGHT;
            float x0 = -w / 2.0F - 6.0F, x1 = w / 2.0F + 6.0F, y0 = -h - 5.0F, y1 = 5.0F;
            // outline, then paper, each a hair closer to the eye
            panel(poseStack, collector, x0 - 1.0F, y0 - 1.0F, x1 + 1.0F, y1 + 1.0F, EDGE, light);
            tail(poseStack, collector, y1 + 1.0F, 1.0F, EDGE, light);
            poseStack.translate(0.0F, 0.0F, 0.4F);
            panel(poseStack, collector, x0, y0, x1, y1, PAPER, light);
            tail(poseStack, collector, y1 - 0.5F, 0.0F, PAPER, light);
            poseStack.translate(0.0F, 0.0F, 0.4F);
            float y = -h;
            for (FormattedCharSequence line : lines) {
                collector.submitText(poseStack, -w / 2.0F, y, line, false, Font.DisplayMode.NORMAL, light, INK, 0, 0);
                y += 10.0F;
            }
            poseStack.popPose();
        }
    }

    /** A bubble of pictograms: rows of 16-pixel glyphs that pop in one after the other. */
    private static void submitSigns(PoseStack poseStack, SubmitNodeCollector collector, Font font, Entity e, Bubble b, Vec3 pos, Vec3 cam,
                                    CameraRenderState camera, double dist, float age, float partial) {
        String[] rows = b.text.split("\n", -1);
        int shown = Math.min(b.text.length(), Math.max(1, (int) (age * SIGNS_PER_TICK) + 1));
        int w = 0;
        for (String row : rows) {
            w = Math.max(w, font.width(signRow(row)));
        }
        final int pitch = 18;
        int h = rows.length * pitch - 2;
        float in = Math.min(1.0F, age / 4.0F);
        float out = Math.min(1.0F, (b.ticks - age) / 5.0F);
        float k = Math.max(0.0F, Math.min(in, out));
        float pop = k * (1.0F + 0.15F * (float) Math.sin(Math.min(1.0F, age / 6.0F) * Math.PI));
        float s = 0.021F * pop * (float) Math.max(1.0, Math.sqrt(dist) / 9.0);
        if (s <= 0.0F) {
            return;
        }
        poseStack.pushPose();
        double top = e instanceof com.naufraghi.entity.Tobia tobia ? Mth.lerp(Mth.lerp(partial, tobia.sitO, tobia.sit), 2.0, 1.42) : e.getBbHeight();
        poseStack.translate(pos.x - cam.x, pos.y - cam.y + top + 0.5 + rows.length * 0.19, pos.z - cam.z);
        poseStack.rotate(camera.orientation);
        poseStack.scale(s, -s, s);
        int light = LightCoordsUtil.FULL_BRIGHT;
        float x0 = -w / 2.0F - 6.0F, x1 = w / 2.0F + 6.0F, y0 = -h - 5.0F, y1 = 5.0F;
        panel(poseStack, collector, x0 - 1.0F, y0 - 1.0F, x1 + 1.0F, y1 + 1.0F, EDGE, light);
        tail(poseStack, collector, y1 + 1.0F, 1.0F, EDGE, light);
        poseStack.translate(0.0F, 0.0F, 0.4F);
        panel(poseStack, collector, x0, y0, x1, y1, PAPER, light);
        tail(poseStack, collector, y1 - 0.5F, 0.0F, PAPER, light);
        poseStack.translate(0.0F, 0.0F, 0.4F);
        // a glyph spans 6 pixels above the line's y to 10 below: each row starts 6 pixels down
        float y = -h + 6.0F;
        int left = shown;
        for (String row : rows) {
            int rw = font.width(signRow(row));
            String part = row.substring(0, Math.max(0, Math.min(row.length(), left)));
            left -= row.length() + 1;
            if (!part.isEmpty()) {
                collector.submitText(poseStack, -rw / 2.0F, y, signRow(part).getVisualOrderText(), false, Font.DisplayMode.NORMAL, light,
                        0xFFFFFFFF, 0, 0);
            }
            y += pitch;
        }
        poseStack.popPose();
    }

    /** A rectangle with the corners cut. */
    private static void panel(PoseStack poseStack, SubmitNodeCollector collector, float x0, float y0, float x1, float y1, int color, int light) {
        collector.submitTextBackground(poseStack, x0 + 2.0F, y0, x1 - 2.0F, y1, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x0, y0 + 2.0F, x0 + 2.0F, y1 - 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x1 - 2.0F, y0 + 2.0F, x1, y1 - 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x0 + 1.0F, y0 + 1.0F, x0 + 2.0F, y0 + 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x1 - 2.0F, y0 + 1.0F, x1 - 1.0F, y0 + 2.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x0 + 1.0F, y1 - 2.0F, x0 + 2.0F, y1 - 1.0F, color, Font.DisplayMode.NORMAL, light);
        collector.submitTextBackground(poseStack, x1 - 2.0F, y1 - 2.0F, x1 - 1.0F, y1 - 1.0F, color, Font.DisplayMode.NORMAL, light);
    }

    /** The little tail under the balloon, pointing down at the speaker. */
    private static void tail(PoseStack poseStack, SubmitNodeCollector collector, float y, float grow, int color, int light) {
        for (int i = 0; i < 4; i++) {
            float half = 4.0F - i + grow;
            collector.submitTextBackground(poseStack, -half, y + i * 1.5F, half, y + (i + 1) * 1.5F + (i == 3 ? grow : 0.0F), color, Font.DisplayMode.NORMAL, light);
        }
    }
}
