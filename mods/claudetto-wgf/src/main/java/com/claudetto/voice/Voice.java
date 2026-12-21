package com.claudetto.voice;

import org.jspecify.annotations.Nullable;

/**
 * His voice, seen from the rest of the mod. The real work is in {@link ClaudettoVoicePlugin}, which exists only when
 * Simple Voice Chat is installed: without it {@link #available()} is false and he only writes in the chat.
 */
public final class Voice {
    /** What the plugin does: speak a line, stop speaking. */
    interface Backend {
        boolean say(String text);

        void stop();
    }

    private static volatile @Nullable Backend backend;
    /** The bot as a Minecraft entity (for the audio channel and the distance of who speaks), set every second. */
    private static volatile @Nullable Object bot;

    private Voice() {}

    static void install(Backend b) {
        backend = b;
    }

    static @Nullable Object bot() {
        return bot;
    }

    public static void setBot(@Nullable Object entity) {
        bot = entity;
    }

    public static boolean available() {
        return backend != null;
    }

    /** Speaks the line in the voice chat, after the ones still being said. False if there is no voice. */
    public static boolean say(String text) {
        Backend b = backend;
        return b != null && b.say(text);
    }

    public static void stop() {
        Backend b = backend;
        if (b != null) b.stop();
    }

    /** /claudetto ricarica: a voice ElevenLabs refused before is tried again. */
    public static void configReloaded() {
        ElevenLabs.forgetRefusal();
    }

    /**
     * What ElevenLabs answered to a key: {@code code} 200 = it works; with {@code spareOnly} the chosen voice
     * ({@code voice}) was refused with that code but the spare one works. {@code defaultVoice}: it is Chris Basetta.
     */
    public record KeyCheck(int code, boolean spareOnly, String detail, boolean defaultVoice, String voice) {}

    /** /claudetto chiave elevenlabs: tries the key with a 3-character line (blocking: call it off the server thread). */
    public static KeyCheck checkKey(String key) throws java.io.IOException, InterruptedException {
        return ElevenLabs.check(key);
    }

    /** The key of that check is now in the settings: he uses the spare voice at once if the chosen one was refused. */
    public static void keyAccepted(KeyCheck check) {
        ElevenLabs.keyAccepted(check);
    }
}
