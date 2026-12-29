package com.elementi.client.guide;

import com.elementi.Elementi;
import com.elementi.ModSounds;
import com.elementi.client.ClientGame;
import com.elementi.client.hud.Text;
import com.elementi.client.hud.Titles;
import com.elementi.client.mixin.BossHealthOverlayAccessor;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.guide.GuideNet;
import com.elementi.guide.Route;
import com.elementi.guide.Step;
import com.elementi.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The guide to the dragon (or to the Warden), with no words: a row of icons (one per step of the
 * world's route: done, to do now, still to come), the big icon of the step to do with a bar that
 * fills up, a compass arrow and a column of light where to go, and a celebration when a step is done.
 */
public final class GuideClient {
    private GuideClient() {
    }

    private static final Identifier ARROW = Elementi.id("textures/gui/compass_arrow.png");
    private static final Identifier CHECK = Elementi.id("textures/gui/check.png");
    /** Beams farther than this are drawn at this distance, in the right direction (so they are always on the horizon). */
    private static final double BEAM_MAX = 150.0;

    private static GuideNet.GuideState state;
    private static ItemStack[] icons;
    private static int celebrating = -1;
    private static Route celebratingRoute = Route.DRAGON;
    private static int celebrateAge;
    private static int fireworks;
    private static int ticks;
    private static final Random RANDOM = new Random();

    public static void receive(GuideNet.GuideState s) {
        state = s;
    }

    public static void reset() {
        state = null;
        celebrating = -1;
        fireworks = 0;
    }

    private static ItemStack icon(Step step) {
        if (icons == null) {
            icons = new ItemStack[Step.ALL.length];
            for (Step s : Step.ALL) {
                icons[s.ordinal()] = new ItemStack(s.icon);
            }
        }
        return icons[step.ordinal()];
    }

    /** The route of this world (dragon or Warden), as the server said. */
    public static Route route() {
        return state == null ? Route.DRAGON : Route.byId(state.route());
    }

    /** Is the guide shown to the local player? */
    private static boolean shown() {
        return state != null && state.on() && Minecraft.getInstance().player != null;
    }

    // ------------------------------------------------------------------ celebration

    public static void celebrate(int route, int step) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        celebratingRoute = Route.byId(route);
        celebrating = step;
        celebrateAge = 0;
        if (step >= celebratingRoute.victory()) {
            fireworks = 240;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.VICTORY, 1.0F, 1.0F));
        } else {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F));
            for (int i = 0; i < 40; i++) {
                double a = RANDOM.nextDouble() * Math.PI * 2.0;
                double r = 0.6 + RANDOM.nextDouble() * 0.5;
                player.level().addParticle(ParticleTypes.TOTEM_OF_UNDYING, player.getX() + Math.cos(a) * r, player.getY() + 0.3 + RANDOM.nextDouble() * 1.6,
                        player.getZ() + Math.sin(a) * r, Math.cos(a) * 0.25, 0.25 + RANDOM.nextDouble() * 0.3, Math.sin(a) * 0.25);
            }
        }
    }

    public static void tick(Minecraft mc) {
        ticks++;
        if (celebrating >= 0 && ++celebrateAge > 90) {
            celebrating = -1;
        }
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (fireworks > 0 && player != null && level != null) {
            fireworks--;
            if (fireworks % 9 == 0) {
                double a = RANDOM.nextDouble() * Math.PI * 2.0;
                double r = 6.0 + RANDOM.nextDouble() * 10.0;
                int c1 = Mth.hsvToRgb(RANDOM.nextFloat(), 0.7F, 1.0F);
                int c2 = Mth.hsvToRgb(RANDOM.nextFloat(), 0.5F, 1.0F);
                FireworkExplosion.Shape shape = FireworkExplosion.Shape.values()[RANDOM.nextInt(FireworkExplosion.Shape.values().length)];
                level.createFireworks(player.getX() + Math.cos(a) * r, player.getY() + 8.0 + RANDOM.nextDouble() * 8.0, player.getZ() + Math.sin(a) * r,
                        0.0, 0.0, 0.0, List.of(new FireworkExplosion(shape, IntList.of(c1, c2), IntList.of(0xFFFFFF), true, true)), true);
            }
        }
    }

    // ------------------------------------------------------------------ HUD

    /** What only one element can do, in this step. */
    private static Exclusive[] needs(Step step) {
        return switch (step) {
            case NETHER -> new Exclusive[]{Exclusive.WATER, Exclusive.DEEP, Exclusive.PORTAL};
            case STRONGHOLD -> new Exclusive[]{Exclusive.EYES};
            case END, DRAGON -> new Exclusive[]{Exclusive.CRYSTAL, Exclusive.DRAGON};
            default -> new Exclusive[0];
        };
    }

    /** Who is needed now: the symbol and the name of whoever has it, or the relic to look for. */
    private static void needed(GuiGraphicsExtractor g, Font font, Step step, int x, int y) {
        final float small = 0.8F;
        List<Component> names = new ArrayList<>();
        List<Exclusive> what = new ArrayList<>();
        float wide = 0.0F;
        for (Exclusive e : needs(step)) {
            if (!Titles.locked(e)) {
                continue;
            }
            Component name = null;
            for (Net.Person p : ClientGame.people()) {
                if (p.element() == e.element.ordinal() && (name == null || p.online())) {
                    name = Component.literal(p.name()).withColor(e.element.text);
                }
            }
            what.add(e);
            names.add(name);
            wide += 12.0F + (name == null ? 11.0F : font.width(name) * small + 5.0F);
        }
        if (what.isEmpty()) {
            return;
        }
        g.fill(x - 2, y - 2, x + Math.round(wide), y + 11, 0x90000000);
        float at = x;
        for (int i = 0; i < what.size(); i++) {
            Element e = what.get(i).element;
            g.text(font, e.glyph(), Math.round(at), y, 0xFFFFFFFF);
            at += 12.0F;
            if (names.get(i) == null) {
                g.pose().pushMatrix();
                g.pose().translate(at - 1.0F, y - 1.0F);
                g.pose().scale(0.65F, 0.65F);
                g.blit(RenderPipelines.GUI_TEXTURED, Elementi.id("textures/item/reliquia_" + e.id + ".png"), 0, 0, 0.0F, 0.0F, 16, 16, 16, 16, 16, 16, 0xFFFFFFFF);
                g.pose().popMatrix();
                at += 11.0F;
            } else {
                Text.left(g, font, names.get(i), at, y + 1.5F, small, 0xFFFFFFFF);
                at += font.width(names.get(i)) * small + 5.0F;
            }
        }
    }

    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (!shown()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float time = ticks + partial;
        Minecraft mc = Minecraft.getInstance();
        int done = state.done();
        int current = state.current();
        Route route = route();
        int n = route.size();

        // the path: one small icon per step
        int x0 = 6;
        int y0 = 6;
        int gap = 15;
        g.fill(x0 - 3, y0 - 3, x0 + gap * n + 1, y0 + 15, 0x70000000);
        for (int i = 0; i < n; i++) {
            int x = x0 + i * gap;
            boolean isDone = (done & (1 << i)) != 0;
            boolean isCurrent = i == current;
            if (i > 0) {
                g.fill(x - 3, y0 + 6, x, y0 + 7, isDone ? 0xFF60E060 : 0xFF404040);
            }
            if (isCurrent) {
                float pulse = 0.5F + 0.5F * Mth.sin(time * 0.25F);
                int c = 0xFF000000 | route.step(i).color;
                g.outline(x - 2, y0 - 2, 16, 16, ARGB.color((int) (120 + 135 * pulse), c));
            }
            g.pose().pushMatrix();
            g.pose().translate(x, y0);
            g.pose().scale(0.75F, 0.75F);
            g.item(icon(route.step(i)), 0, 0);
            g.pose().popMatrix();
            if (!isDone && !isCurrent) {
                g.fill(x, y0, x + 12, y0 + 12, 0xB0000000);
            }
            if (isDone) {
                g.blit(RenderPipelines.GUI_TEXTURED, CHECK, x + 5, y0 + 5, 0, 0, 8, 8, 8, 8, 8, 8);
            }
        }

        if (current >= n) {
            // the dragon (or the Warden) is dead: the trophy
            g.pose().pushMatrix();
            g.pose().translate(x0, y0 + 20);
            g.pose().scale(2.0F, 2.0F);
            g.item(icon(route.last()), 0, 0);
            g.pose().popMatrix();
            return;
        }

        // the step to do now: a big icon that breathes, and its bar
        Step step = route.step(current);
        int color = 0xFF000000 | step.color;
        int bx = x0;
        int by = y0 + 20;
        float breathe = 1.0F + 0.06F * Mth.sin(time * 0.15F);
        g.fill(bx - 3, by - 3, bx + 37, by + 37, 0x90000000);
        g.outline(bx - 3, by - 3, 40, 40, color);
        g.pose().pushMatrix();
        g.pose().translate(bx + 16, by + 16);
        g.pose().scale(2.0F * breathe, 2.0F * breathe);
        g.item(icon(step), -8, -8);
        g.pose().popMatrix();
        int max = state.max();
        if (max > 0) {
            int progress = Math.min(state.progress(), max);
            int barX = bx + 42;
            int barY = by + 12;
            if (max <= 16) {
                for (int i = 0; i < max; i++) {
                    int sx = barX + i * 9;
                    g.fill(sx, barY, sx + 7, barY + 10, 0xA0000000);
                    if (i < progress) {
                        g.fill(sx + 1, barY + 1, sx + 6, barY + 9, color);
                    } else {
                        g.outline(sx, barY, 7, 10, 0xFF505050);
                    }
                }
            } else {
                int w = 120;
                g.fill(barX, barY, barX + w, barY + 10, 0xA0000000);
                g.fill(barX + 1, barY + 1, barX + 1 + (w - 2) * progress / max, barY + 9, color);
            }
        }

        needed(g, mc.font, step, bx + 42, by + (max > 0 ? 26 : 12));

        // the compass: an arrow towards the nearest place of this step in this dimension
        LocalPlayer player = mc.player;
        Vec3 target = nearestTarget(player.level(), player.position());
        if (target != null) {
            int bosses = ((BossHealthOverlayAccessor) mc.gui.hud.getBossOverlay()).elementi$events().size();
            int cx = g.guiWidth() / 2;
            int cy = 22 + bosses * 19;
            double dx = target.x - player.getX();
            double dz = target.z - player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            float bearing = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
            float rel = Mth.wrapDegrees(bearing - player.getViewYRot(partial));
            g.fill(cx - 15, cy - 15, cx + 15, cy + 15, 0x60000000);
            g.outline(cx - 15, cy - 15, 30, 30, color);
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            if (dist < 4.0) {
                float s = 1.0F + 0.25F * Mth.sin(time * 0.4F);
                g.pose().scale(s, s);
                g.item(icon(step), -8, -8);
            } else {
                g.pose().rotate(rel * Mth.DEG_TO_RAD);
                g.blit(RenderPipelines.GUI_TEXTURED, ARROW, -12, -12, 0, 0, 24, 24, 32, 32, 32, 32, color);
            }
            g.pose().popMatrix();
            double dy = target.y - player.getY();
            String label = (int) dist + (dy > 12 ? " ▲" : dy < -12 ? " ▼" : "");
            g.centeredText(mc.font, Component.literal(label), cx, cy + 18, 0xFFFFFFFF);
        }
    }

    /** The big icon in the middle of the screen when a step is done. */
    public static void celebration(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (celebrating < 0 || Minecraft.getInstance().player == null) {
            return;
        }
        float age = celebrateAge + delta.getGameTimeDeltaPartialTick(false);
        Route route = celebratingRoute;
        Step step = route.step(Math.min(celebrating, route.size() - 1));
        float pop = age < 6 ? age / 6.0F * 1.3F : age < 12 ? Mth.lerp((age - 6) / 6.0F, 1.3F, 1.0F) : 1.0F;
        float alpha = age > 70 ? Math.max(0.0F, 1.0F - (age - 70) / 20.0F) : 1.0F;
        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2 - 40;
        int color = step.color;
        // rays
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(age * 0.03F);
        for (int i = 0; i < 12; i++) {
            g.pose().rotate(Mth.TWO_PI / 12.0F);
            g.fill(-2, -60, 2, -24, ARGB.color((int) (110 * alpha), color));
        }
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(4.0F * pop, 4.0F * pop);
        g.item(icon(step), -8, -8);
        g.pose().popMatrix();
        if (celebrating < route.victory()) {
            g.pose().pushMatrix();
            g.pose().translate(cx + 22 * pop, cy + 22 * pop);
            g.pose().scale(2.0F * pop, 2.0F * pop);
            g.blit(RenderPipelines.GUI_TEXTURED, CHECK, -4, -4, 0, 0, 8, 8, 8, 8, 8, 8, ARGB.white(alpha));
            g.pose().popMatrix();
        }
    }

    // ------------------------------------------------------------------ world

    private static int dimIndex(Level level) {
        if (level.dimension() == Level.NETHER) {
            return 1;
        }
        return level.dimension() == Level.END ? 2 : 0;
    }

    private static List<Vec3> targets(Level level) {
        List<Vec3> list = new ArrayList<>();
        if (state == null) {
            return list;
        }
        int dim = dimIndex(level);
        for (GuideNet.Target t : state.targets()) {
            if (t.dim() == dim) {
                list.add(new Vec3(t.x() + 0.5, t.y(), t.z() + 0.5));
            }
        }
        return list;
    }

    private static Vec3 nearestTarget(Level level, Vec3 from) {
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (Vec3 t : targets(level)) {
            double d = t.distanceToSqr(from);
            if (d < bestD) {
                bestD = d;
                best = t;
            }
        }
        return best;
    }

    /** The columns of light on the places of the current step. */
    public static void submit(LevelRenderContext context) {
        if (!shown() || state.current() >= route().size()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        int color = 0xFF000000 | route().step(state.current()).color;
        for (Vec3 t : targets(level)) {
            beam(context.poseStack(), context, camera, t, color, level.getGameTime() + partial, 1.0F, 320);
        }
    }

    /** A beacon-like column of light at {@code at} (moved closer if it is very far). */
    public static void beam(PoseStack poseStack, LevelRenderContext context, Vec3 camera, Vec3 at, int color, float time, float width, int top) {
        double dx = at.x - camera.x;
        double dz = at.z - camera.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        double x = at.x;
        double y = at.y;
        double z = at.z;
        float w = width;
        if (dist > BEAM_MAX) {
            double k = BEAM_MAX / dist;
            x = camera.x + dx * k;
            z = camera.z + dz * k;
            y = Math.min(at.y, camera.y - 40.0);
            w *= (float) Math.min(3.0, 1.0 / k * 0.6);
        }
        int height = Math.max(4, top - (int) Math.floor(y));
        poseStack.pushPose();
        poseStack.translate(x - 0.5 - camera.x, Math.floor(y) - camera.y, z - 0.5 - camera.z);
        BeaconRenderer.submitBeaconBeam(poseStack, context.submitNodeCollector(), BeaconRenderer.BEAM_LOCATION, 1.0F, time, 0, height,
                color, 0.2F * w, 0.25F * w);
        poseStack.popPose();
    }
}
