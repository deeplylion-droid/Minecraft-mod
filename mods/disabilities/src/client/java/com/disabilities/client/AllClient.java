package com.disabilities.client;

import com.disabilities.client.compat.LetaleClient;
import com.disabilities.client.guide.GuideClient;
import com.disabilities.client.screen.RemovalScreen;
import com.disabilities.condition.AllHand;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.guide.GuideNet;
import com.disabilities.net.AllNet;
import com.disabilities.sound.ModSounds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * "Every disability at once" (1.3.0) on the client: the clock the server sends (counted down here in between), and what
 * is on screen now ({@link com.disabilities.client.hud.AllHud} draws it): the rain of icons at the start, those that
 * change turn, who got rid of what, the panel at the end; and the screen to take one off after a death.
 */
public final class AllClient {
    private AllClient() {
    }

    /** The start: an icon leaves the edge every this many ticks and takes {@link #FLY} to get to the middle. */
    public static final int EVERY = 2;
    public static final int FLY = 12;
    /** Everything stays in the middle until this many ticks after the last one landed, then flies to the list. */
    public static final int STAY = 34;
    public static final int LEAVE = 18;
    public static final int TURN_TICKS = 70;
    public static final int NEWS_TICKS = 110;
    public static final int GONE_TICKS = 52;
    public static final int END_TICKS = 700;

    /** Somebody got rid of something ({@code condition} null = of everything). */
    public record News(UUID who, String name, Condition condition, int left, long at) {
    }

    private static long ticks;
    private static AllNet.State state;
    private static int left;
    private static AllNet.Scene pending;
    private static long startAt = -1;
    private static List<Condition> startIcons = List.of();
    private static long startActive;
    private static long turnAt = -1;
    private static long turnOut;
    private static long turnIn;
    private static final ArrayDeque<News> NEWS = new ArrayDeque<>();
    private static Condition gone;
    private static long goneAt = -1;
    private static int owed;
    private static AllNet.End end;
    private static long endAt = -1;

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(AllNet.State.TYPE, (payload, context) -> {
            state = payload;
            left = payload.left();
            if (!payload.on()) {
                owed = 0;
                startAt = -1;
                pending = null;
                turnAt = -1;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(AllNet.Scene.TYPE, (payload, context) -> scene(payload));
        ClientPlayNetworking.registerGlobalReceiver(AllNet.OpenRemoval.TYPE, (payload, context) -> {
            owed = payload.owed();
            if (context.client().gui.screen() instanceof RemovalScreen screen) {
                screen.again();
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(AllNet.End.TYPE, (payload, context) -> {
            end = payload;
            endAt = ticks + 110;
        });
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
    }

    public static void reset() {
        state = null;
        pending = null;
        startAt = -1;
        turnAt = -1;
        goneAt = -1;
        endAt = -1;
        end = null;
        owed = 0;
        NEWS.clear();
        GuideClient.reset();
    }

    private static void scene(AllNet.Scene s) {
        switch (s.kind()) {
            case AllNet.START -> {
                pending = s;
                startAt = -1;
                NEWS.clear();
                endAt = -1;
                RerollClient.stopReveal();
            }
            case AllNet.TURN -> {
                turnAt = ticks;
                turnOut = s.a();
                turnIn = s.b();
                play(ModSounds.SHUFFLE_SHORT, 1.0F, 0.9F);
            }
            case AllNet.REMOVED -> {
                Condition c = Condition.byOrdinal(s.n());
                LocalPlayer me = Me.player();
                if (c != null && me != null && me.getUUID().equals(s.who())) {
                    gone = c;
                    goneAt = ticks;
                    play(SoundEvents.PLAYER_LEVELUP, 1.0F, 0.7F);
                    play(ModSounds.CAST_OFF, 0.8F, 1.0F);
                } else {
                    news(new News(s.who(), s.name(), c, (int) s.a(), ticks));
                    play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 0.5F);
                }
            }
            case AllNet.HEALED -> {
                news(new News(s.who(), s.name(), null, 0, ticks));
                play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F);
            }
            case AllNet.STOP -> {
                NEWS.clear();
                turnAt = -1;
                endAt = -1;
                play(ModSounds.CAST_OFF, 1.0F, 1.0F);
            }
            default -> {
            }
        }
    }

    private static void news(News n) {
        while (NEWS.size() >= 3) {
            NEWS.removeFirst();
        }
        NEWS.addLast(n);
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private static boolean ready(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.player.tickCount > 20 && !(mc.gui.screen() instanceof LevelLoadingScreen)
                && !LetaleClient.cinematic();
    }

    public static void tick(Minecraft mc) {
        ticks++;
        GuideClient.tick(mc);
        if (on() && !state.paused() && left > 1) {
            left--;
        }
        if (pending != null && startAt < 0 && ready(mc)) {
            startAt = ticks;
            startActive = pending.a();
            startIcons = new ArrayList<>(Picks.list(pending.b()));
            java.util.Collections.shuffle(startIcons, new java.util.Random(ticks));
            pending = null;
        }
        if (startAt >= 0) {
            long t = ticks - startAt;
            int n = startIcons.size();
            if (t >= FLY && t < FLY + (long) n * EVERY && (t - FLY) % EVERY == 0) {
                play(ModSounds.CARD, 0.7F + 0.9F * (t - FLY) / (float) (n * EVERY), 0.8F);
            }
            if (t == landed()) {
                play(SoundEvents.ANVIL_LAND, 0.6F, 0.5F);
                play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7F, 0.6F);
            }
            if (t == landed() + STAY) {
                play(ModSounds.SHUFFLE, 1.2F, 0.7F);
            }
            if (t > landed() + STAY + LEAVE) {
                startAt = -1;
            }
        }
        NEWS.removeIf(n -> ticks - n.at() > NEWS_TICKS);
        // the list to take one off cannot be avoided: it comes back whenever no other screen is open
        LocalPlayer me = mc.player;
        if (owed > 0 && me != null) {
            AllHand hand = ModData.hand(me);
            if (hand.owed() == 0 || !hand.in()) {
                owed = 0;
            } else if (mc.gui.screen() == null && me.isAlive() && ready(mc)) {
                mc.gui.setScreen(new RemovalScreen());
            }
        }
    }

    // ------------------------------------------------------------------ what the HUD reads

    /** The challenge is on, and this player is in it. */
    public static boolean on() {
        LocalPlayer me = Me.player();
        return state != null && state.on() && me != null && ModData.hand(me).in();
    }

    public static boolean paused() {
        return state != null && state.paused();
    }

    /** Ticks to the next turn. */
    public static int left() {
        return left;
    }

    public static long landed() {
        return FLY + (long) startIcons.size() * EVERY;
    }

    /** Ticks since the rain started (-1 = not now). */
    public static float startTime(float partial) {
        return startAt < 0 ? -1.0F : ticks - startAt + partial;
    }

    /** The list waits for the icons of the start to get there. */
    public static boolean raining() {
        return pending != null || startAt >= 0;
    }

    public static List<Condition> startIcons() {
        return startIcons;
    }

    public static long startActive() {
        return startActive;
    }

    public static float turnTime(float partial) {
        return turnAt < 0 || ticks - turnAt > TURN_TICKS || raining() ? -1.0F : ticks - turnAt + partial;
    }

    public static long turnOut() {
        return turnOut;
    }

    public static long turnIn() {
        return turnIn;
    }

    public static Iterable<News> news() {
        return NEWS;
    }

    public static float age(long at, float partial) {
        return ticks - at + partial;
    }

    public static Condition gone() {
        return gone;
    }

    public static float goneTime(float partial) {
        return goneAt < 0 || ticks - goneAt > GONE_TICKS ? -1.0F : ticks - goneAt + partial;
    }

    public static AllNet.End end() {
        return end;
    }

    public static float endTime(float partial) {
        return end == null || endAt < 0 || ticks < endAt || ticks - endAt > END_TICKS ? -1.0F : ticks - endAt + partial;
    }
}
