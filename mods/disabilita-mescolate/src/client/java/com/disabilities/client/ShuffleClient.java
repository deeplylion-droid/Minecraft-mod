package com.disabilities.client;

import com.disabilities.net.Net;
import com.disabilities.server.Shuffler;
import com.disabilities.sound.ModSounds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/**
 * Disabilità Mescolate on the client: the countdown the server sends every second (counted down here
 * in between, so the HUD moves smoothly), the ticking of the last ten seconds, and the cards of the
 * shuffle on the player's screen ({@link com.disabilities.client.hud.ShuffleHud}).
 */
public final class ShuffleClient {
    private ShuffleClient() {
    }

    /** The cards on screen, in client ticks: flip of the old hand, riffle, deal, hold, flight to the corner. */
    public static final int RIFFLE = 12;
    public static final int DEAL = 34;
    /** One card every this many ticks; each flips {@link #TRAVEL} ticks after leaving the deck. */
    public static final int DEAL_EVERY = 7;
    public static final int TRAVEL = 6;
    public static final int FLIP = 6;
    public static final int LEAVE = 88;
    public static final int END = 104;

    private static int left;
    private static int period;
    private static int mode = -1;
    private static int round;
    private static long ticks;

    private static long revealStart = -1;
    private static int before;
    private static int after;
    private static int revealRound;
    private static List<String> from = List.of();

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Net.Countdown.TYPE, (payload, context) -> {
            left = payload.left();
            period = payload.period();
            mode = payload.mode();
            round = payload.round();
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Shuffled.TYPE, (payload, context) -> {
            before = payload.before();
            after = payload.after();
            from = List.copyOf(payload.from());
            revealRound = payload.round();
            revealStart = ticks;
            play(ModSounds.SHUFFLE, 1.0F, 1.0F);
        });
    }

    public static void reset() {
        left = 0;
        period = 0;
        mode = -1;
        revealStart = -1;
    }

    public static void tick(Minecraft mc) {
        ticks++;
        if (mode == Shuffler.MODE_RUNNING && left > 0) {
            int was = seconds(left);
            left--;
            int now = seconds(left);
            if (now != was && now >= 1 && now <= 10 && left > 0 && !revealing()) {
                // a click for each of the last ten seconds, a higher bell for the last three
                if (now <= 3) {
                    play(SoundEvents.NOTE_BLOCK_PLING.value(), 0.5F + 0.25F * (3 - now), 0.7F);
                } else {
                    play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F + (10 - now) * 0.05F, 0.6F);
                }
            }
        }
        if (revealStart >= 0) {
            long t = ticks - revealStart;
            for (int k = 0; k < count(); k++) {
                if (t == DEAL + (long) DEAL_EVERY * k + TRAVEL) {
                    play(ModSounds.CARD, 0.9F + 0.08F * k, 1.0F);
                }
            }
            if (t == LEAVE) {
                play(ModSounds.SHUFFLE_SHORT, 1.3F, 0.5F);
            }
            if (t > END) {
                revealStart = -1;
            }
        }
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    /** Whole seconds shown for {@code ticks} ticks left (2:41 = 161). */
    public static int seconds(int ticks) {
        return (ticks + 19) / 20;
    }

    public static int left() {
        return left;
    }

    public static int period() {
        return period;
    }

    public static int mode() {
        return mode;
    }

    public static int round() {
        return round;
    }

    /** True while the cards of a shuffle are on screen (the icons in the corner wait for them). */
    public static boolean revealing() {
        return revealStart >= 0;
    }

    /** Ticks since the shuffle, with the partial tick. */
    public static float revealTime(float partial) {
        return revealStart < 0 ? -1.0F : ticks - revealStart + partial;
    }

    public static int before() {
        return before;
    }

    public static int after() {
        return after;
    }

    public static int revealRound() {
        return revealRound;
    }

    /** Who had the new card number {@code k} before ("" = nobody). */
    public static String from(int k) {
        return k < from.size() ? from.get(k) : "";
    }

    private static int count() {
        return Integer.bitCount(after);
    }

    /** "3 minuti", "90 secondi", for the chooser. */
    public static Component periodText() {
        int seconds = period / 20;
        if (seconds % 60 == 0) {
            return seconds == 60 ? Component.translatable("disabilities.time.minute")
                    : Component.translatable("disabilities.time.minutes", seconds / 60);
        }
        return Component.translatable("disabilities.time.seconds", seconds);
    }

    /** The line under the chooser's title. */
    public static Component chooserSubtitle() {
        return period > 0 ? Component.translatable("disabilities.chooser.subtitle_shuffle", periodText())
                : Component.translatable("disabilities.chooser.subtitle");
    }
}
