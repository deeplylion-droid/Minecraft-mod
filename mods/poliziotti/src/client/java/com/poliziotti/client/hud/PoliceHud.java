package com.poliziotti.client.hud;

import com.poliziotti.Poliziotti;
import com.poliziotti.crime.CrimeKind;
import com.poliziotti.crime.Radio;
import com.poliziotti.item.MagnifierItem;
import com.poliziotti.item.ModItems;
import com.poliziotti.net.Net;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The radio box at the top of the screen (what happened, which way, how far: exact with the golden
 * radio, rough and crackling with the tin cans), the red column over an exact alert, the flashes
 * (camera, smoke bomb) and the red of a punch, and what you see through the magnifying glass and the
 * crime scanner.
 */
public final class PoliceHud {
    private PoliceHud() {
    }

    private static final Identifier LENS = Poliziotti.id("textures/gui/magnifier.png");
    private static final Identifier RADAR = Poliziotti.id("textures/gui/scanner.png");
    private static final Identifier ARROW = Poliziotti.id("textures/gui/arrow.png");
    private static final int ALERT_TICKS = 300;

    private record Alert(int what, Vec3 at, boolean exact, long start) {
    }

    private static final List<Alert> ALERTS = new ArrayList<>();
    private static float flash;
    private static float hurt;
    private static final ItemStack[] ICONS = new ItemStack[CrimeKind.values().length + 1];

    public static void receive(Net.Alert p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        ALERTS.add(0, new Alert(p.crime(), new Vec3(p.x(), p.y(), p.z()), p.exact(), mc.level.getGameTime()));
        while (ALERTS.size() > 3) {
            ALERTS.remove(ALERTS.size() - 1);
        }
    }

    public static void flash(float k) {
        flash = Math.max(flash, k);
    }

    public static void hurt(float k) {
        hurt = Math.max(hurt, Math.min(1.0F, 0.35F + k * 0.25F));
    }

    public static void tick(Minecraft mc) {
        flash *= 0.8F;
        hurt *= 0.88F;
        if (mc.level == null) {
            ALERTS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        ALERTS.removeIf(a -> now - a.start > ALERT_TICKS || now < a.start);
    }

    public static void reset() {
        ALERTS.clear();
        flash = 0.0F;
        hurt = 0.0F;
    }

    private static ItemStack icon(int what) {
        int i = what == Radio.BACKUP ? ICONS.length - 1 : Mth.clamp(what, 0, ICONS.length - 2);
        if (ICONS[i] == null) {
            Item item;
            if (what == Radio.BACKUP) {
                item = ModItems.WHISTLE;
            } else {
                CrimeKind k = CrimeKind.byOrdinal(what);
                item = k == null ? Items.PAPER : switch (k) {
                    case BURGLARY -> Items.CHEST;
                    case PICKPOCKET -> Items.EMERALD;
                    case RUSTLING -> Items.LEAD;
                    case GRAFFITI -> ModItems.SPRAY_CAN;
                    case VANDALISM -> Items.GLASS_PANE;
                    case MUGGING -> ModItems.BASEBALL_BAT;
                };
            }
            ICONS[i] = new ItemStack(item);
        }
        return ICONS[i];
    }

    // ------------------------------------------------------------------ the radio box

    public static void alerts(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || ALERTS.isEmpty() || mc.gui.hud.isHidden()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        long now = mc.level.getGameTime();
        int y = 30;
        int sw = g.guiWidth();
        for (int i = 0; i < ALERTS.size(); i++) {
            Alert a = ALERTS.get(i);
            float age = now - a.start + partial;
            float in = Math.min(1.0F, age / 5.0F);
            float out = Math.min(1.0F, (ALERT_TICKS - age) / 20.0F);
            float alpha = Mth.clamp(Math.min(in, out), 0.0F, 1.0F) * (i == 0 ? 1.0F : 0.6F);
            if (alpha <= 0.02F) {
                continue;
            }
            boolean backup = a.what == Radio.BACKUP;
            CrimeKind kind = backup ? null : CrimeKind.byOrdinal(a.what);
            int color = backup ? 0xFF60A0FF : kind != null ? 0xFF000000 | kind.color : 0xFFFFFFFF;
            Component title = backup ? Component.translatable("poliziotti.radio.backup")
                    : Component.translatable(a.exact ? "poliziotti.radio.exact" : "poliziotti.radio.rough", kind != null ? kind.title() : Component.empty());
            Vec3 me = player.getPosition(partial);
            double dx = a.at.x - me.x;
            double dz = a.at.z - me.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            Component where;
            if (a.exact) {
                where = Component.translatable("poliziotti.radio.distance", (int) Math.round(dist));
            } else {
                // the tin cans: only a rough idea, in steps of 50
                int rough = Math.max(50, (int) (Math.round(dist / 50.0) * 50));
                where = Component.translatable("poliziotti.radio.distance_rough", rough, Component.translatable("poliziotti.dir." + compass(dx, dz)));
            }
            int w = Math.max(mc.font.width(title), mc.font.width(where)) + 50;
            int x = sw / 2 - w / 2;
            int h = 26;
            // a little shake when it comes in, crackles for the tin cans
            int jx = 0;
            if (age < 8.0F) {
                jx = (int) (Mth.sin(age * 3.0F) * (8.0F - age) * 0.5F);
            } else if (!a.exact && ((int) (age * 0.7F) % 11 == 0)) {
                jx = (int) (Mth.sin(age * 9.0F) * 2.0F);
            }
            x += jx;
            int a8 = (int) (alpha * 255.0F);
            g.fill(x, y, x + w, y + h, ARGB.color((int) (a8 * 0.75F), 0x10, 0x10, 0x18));
            g.fill(x, y, x + 2, y + h, ARGB.color(a8, (color >> 16) & 255, (color >> 8) & 255, color & 255));
            // the alert blinks red and blue for the first seconds
            if (age < 60.0F && ((int) (age / 5.0F) & 1) == 0) {
                g.fill(x, y + h - 1, x + w, y + h, ARGB.color(a8, 0xFF, 0x30, 0x30));
            } else if (age < 60.0F) {
                g.fill(x, y + h - 1, x + w, y + h, ARGB.color(a8, 0x30, 0x60, 0xFF));
            }
            g.item(icon(a.what), x + 5, y + 5);
            g.text(mc.font, title, x + 24, y + 4, ARGB.color(a8, 255, 255, 255));
            g.text(mc.font, where, x + 24, y + 15, ARGB.color(a8, 0xC0, 0xC0, 0xC0));
            // the arrow: where it is from where you look
            float bearing = (float) (Math.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float rel = Mth.wrapDegrees(bearing - player.getYRot(partial));
            if (!a.exact) {
                // the rough direction: only to the nearest eighth of a turn
                rel = Math.round(rel / 45.0F) * 45.0F;
            }
            g.pose().pushMatrix();
            g.pose().translate(x + w - 13, y + h / 2.0F);
            g.pose().rotate(rel * Mth.DEG_TO_RAD);
            g.blit(RenderPipelines.GUI_TEXTURED, ARROW, -8, -8, 0, 0, 16, 16, 16, 16, 16, 16, ARGB.color(a8, (color >> 16) & 255, (color >> 8) & 255,
                    color & 255));
            g.pose().popMatrix();
            y += h + 3;
        }
    }

    private static String compass(double dx, double dz) {
        double angle = Math.atan2(-dz, dx) * Mth.RAD_TO_DEG;
        String[] names = {"east", "north_east", "north", "north_west", "west", "south_west", "south", "south_east"};
        int i = Math.floorMod((int) Math.round(angle / 45.0), 8);
        return names[i];
    }

    /** A red column of light over an exact alert, for the cops with the golden radio. */
    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ALERTS.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        float time = mc.level.getGameTime() + partial;
        for (Alert a : ALERTS) {
            if (!a.exact || a.what == Radio.BACKUP) {
                continue;
            }
            float age = time - a.start;
            float k = Math.min(1.0F, age / 6.0F) * Mth.clamp((ALERT_TICKS - age) / 30.0F, 0.0F, 1.0F);
            double dx = a.at.x - cam.x;
            double dz = a.at.z - cam.z;
            if (k <= 0.0F || dx * dx + dz * dz < 4.0) {
                continue;
            }
            PoseStack poseStack = context.poseStack();
            double far = Math.sqrt(dx * dx + dz * dz);
            double x = a.at.x;
            double z = a.at.z;
            float width = 0.6F * k;
            if (far > 160.0) {
                double s = 160.0 / far;
                x = cam.x + dx * s;
                z = cam.z + dz * s;
                width *= (float) Math.min(3.0, 1.0 / s * 0.6);
            }
            CrimeKind kind = CrimeKind.byOrdinal(a.what);
            int color = 0xFF000000 | (kind != null ? kind.color : 0xFF4040);
            poseStack.pushPose();
            poseStack.translate(x - 0.5 - cam.x, Math.floor(a.at.y) - cam.y, z - 0.5 - cam.z);
            BeaconRenderer.submitBeaconBeam(poseStack, context.submitNodeCollector(), BeaconRenderer.BEAM_LOCATION, 1.0F, time, 0, 40, color,
                    0.2F * width, 0.25F * width);
            poseStack.popPose();
        }
    }

    // ------------------------------------------------------------------ over the whole screen

    public static void overlays(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (player != null && player.isUsingItem() && mc.options.getCameraType().isFirstPerson()) {
            ItemStack using = player.getUseItem();
            int used = player.getTicksUsingItem();
            if (using.is(ModItems.MAGNIFYING_GLASS)) {
                lens(g, w, h, Math.min(1.0F, used / (float) MagnifierItem.LOOK_TICKS));
            } else if (using.is(ModItems.CRIME_SCANNER)) {
                radar(g, w, h, player.tickCount + delta.getGameTimeDeltaPartialTick(false));
            }
        }
        if (hurt > 0.02F) {
            int a = (int) (hurt * 150.0F);
            g.fill(0, 0, w, h, ARGB.color(a, 0xC0, 0x10, 0x10));
        }
        if (flash > 0.02F) {
            g.fill(0, 0, w, h, ARGB.color((int) (Math.min(1.0F, flash) * 235.0F), 255, 255, 255));
        }
    }

    private static void lens(GuiGraphicsExtractor g, int w, int h, float progress) {
        int size = Math.min(w, h);
        int x = (w - size) / 2;
        int y = (h - size) / 2;
        g.fill(0, 0, x, h, 0xFF000000);
        g.fill(x + size, 0, w, h, 0xFF000000);
        g.fill(x, 0, x + size, y, 0xFF000000);
        g.fill(x, y + size, x + size, h, 0xFF000000);
        g.blit(RenderPipelines.GUI_TEXTURED, LENS, x, y, 0, 0, size, size, 256, 256, 256, 256, 0xFFFFFFFF);
        // the dots: the glass makes up its mind
        Minecraft mc = Minecraft.getInstance();
        int dots = 1 + (int) (progress * 3.0F) % 4;
        Component think = Component.translatable("poliziotti.magnifier.looking").append(".".repeat(Math.min(3, dots)));
        g.centeredText(mc.font, think, w / 2, y + size - 30, 0xFFFFE8B0);
    }

    private static void radar(GuiGraphicsExtractor g, int w, int h, float t) {
        int a = 120 + (int) (Mth.sin(t * 0.5F) * 30.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, RADAR, 0, 0, 0, 0, w, h, 256, 256, 256, 256, ARGB.color(a, 255, 255, 255));
        // the sweep line going down the screen
        int y = (int) ((t * 6.0F) % (h + 40)) - 20;
        g.fill(0, y, w, y + 2, 0x6040FF80);
        g.fill(0, y + 2, w, y + 10, 0x2040FF80);
        Minecraft mc = Minecraft.getInstance();
        g.centeredText(mc.font, Component.translatable("poliziotti.scanner.scanning"), w / 2, h - 60, 0xFF40FF80);
    }
}
