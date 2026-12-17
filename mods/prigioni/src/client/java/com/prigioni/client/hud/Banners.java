package com.prigioni.client.hud;

import com.prigioni.ModSounds;
import com.prigioni.client.cctv.CameraView;
import com.prigioni.net.Net;
import com.prigioni.util.Fx;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The big titles across the screen ("RIVOLTA NELLA PRIGIONE DEL POVERO!", "Nuovo livello: Fortezza"...): they slide
 * in on a dark band, stay, and fade; the ones that arrive meanwhile wait their turn (shorter when many are waiting).
 * Each kind plays its sound.
 */
public final class Banners {
    private Banners() {
    }

    private record Banner(Component text, int colour, int ticks, int sound) {
    }

    private static final Deque<Banner> QUEUE = new ArrayDeque<>();
    private static @Nullable Banner current;
    private static int age;

    /** "@key" arguments are translation keys too. */
    public static Component text(String key, java.util.List<String> args) {
        Object[] a = new Object[args.size()];
        for (int i = 0; i < a.length; i++) {
            String s = args.get(i);
            a[i] = s.startsWith("@") ? Component.translatable(s.substring(1)) : s;
        }
        return key.startsWith("#") ? Component.literal(key.substring(1)) : Component.translatable(key, a);
    }

    public static void receive(Net.Banner b) {
        if (QUEUE.size() >= 4) {
            QUEUE.pollFirst();
        }
        QUEUE.addLast(new Banner(text(b.key(), b.args()), b.colour(), Math.max(30, b.ticks()), b.sound()));
    }

    public static void tick(Minecraft mc) {
        if (current != null) {
            age++;
            int life = QUEUE.isEmpty() ? current.ticks : Math.min(current.ticks, 40);
            if (age >= life) {
                current = null;
            }
        }
        if (current == null && !QUEUE.isEmpty()) {
            current = QUEUE.pollFirst();
            age = 0;
            SoundEvent s = sound(current.sound);
            if (s != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(s, 1.0F, 0.9F));
            }
        }
    }

    private static @Nullable SoundEvent sound(int id) {
        return switch (id) {
            case Fx.SOUND_ALARM -> ModSounds.ALARM;
            case Fx.SOUND_RIOT -> ModSounds.RIOT;
            case Fx.SOUND_UPGRADE -> ModSounds.UPGRADE_DONE;
            case Fx.SOUND_CASH -> ModSounds.CASH_BIG;
            case Fx.SOUND_RAID -> ModSounds.RAID_ALARM;
            case Fx.SOUND_FIRE -> ModSounds.FIRE_SIREN;
            case Fx.SOUND_CHEER -> ModSounds.CROWD_CHEER;
            case Fx.SOUND_ERROR -> ModSounds.UI_ERROR;
            case Fx.SOUND_BELL -> ModSounds.BELL;
            default -> null;
        };
    }

    public static void reset() {
        QUEUE.clear();
        current = null;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Banner b = current;
        Minecraft mc = Minecraft.getInstance();
        if (b == null || mc.gui.hud.isHidden() && !CameraView.active()) {
            return;
        }
        float t = age + delta.getGameTimeDeltaPartialTick(false);
        int life = QUEUE.isEmpty() ? b.ticks : Math.min(b.ticks, 40);
        float in = Mth.clamp(t / 6.0F, 0.0F, 1.0F);
        float out = Mth.clamp((life - t) / 8.0F, 0.0F, 1.0F);
        float k = Math.min(in, out);
        if (k <= 0.01F) {
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth();
        int y = (int) (g.guiHeight() * 0.26F);
        float scale = Mth.clamp((w - 40.0F) / Math.max(1, font.width(b.text)), 1.0F, 2.4F);
        int bandH = (int) (12 * scale) + 8;
        int alpha = (int) (0xB0 * k);
        g.fill(0, y - bandH / 2, w, y + bandH / 2, alpha << 24);
        int stripe = ((int) (255 * k) << 24) | (b.colour & 0xFFFFFF);
        g.fill(0, y - bandH / 2, w, y - bandH / 2 + 1, stripe);
        g.fill(0, y + bandH / 2 - 1, w, y + bandH / 2, stripe);
        // slides in from the left, a little punch of size at the start
        float slide = (1.0F - in) * -w * 0.3F;
        float punch = 1.0F + 0.25F * (float) Math.sin(Math.min(1.0F, t / 8.0F) * Math.PI);
        float s = scale * punch;
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F + slide, y);
        g.pose().scale(s, s);
        int colour = ((int) (255 * k) << 24) | (b.colour & 0xFFFFFF);
        g.text(font, b.text, -font.width(b.text) / 2, -4, colour, true);
        g.pose().popMatrix();
    }
}
