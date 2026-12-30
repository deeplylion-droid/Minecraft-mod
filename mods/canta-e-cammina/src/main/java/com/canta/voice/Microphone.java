package com.canta.voice;

import com.canta.Canta;
import com.canta.config.Settings;
import com.canta.net.Net;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * What comes from the singer's microphone. The voice chat gives her sound from its own thread ({@link #sound}); a thread of
 * the mod listens to it ({@link Singing}); the game only asks "does she sing now?". No class of the voice chat in here: the mod
 * works without it (then there is only the key).
 */
public final class Microphone {
    private Microphone() {
    }

    private static volatile @Nullable UUID who;
    private static volatile boolean present;
    private static volatile boolean heard;
    private static final Set<UUID> KEYS = ConcurrentHashMap.newKeySet();
    private static @Nullable Singing singing;
    private static @Nullable Listener listener;
    private static boolean debug;
    private static int meterTimer;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            debug = Boolean.getBoolean("canta.debug") || Files.exists(FabricLoader.getInstance().getGameDir().resolve("canta.debug"));
            try (InputStream net = Microphone.class.getResourceAsStream("/canta/orecchio.bin"); InputStream taste = Microphone.class.getResourceAsStream("/canta/canto.bin")) {
                if (net == null || taste == null) {
                    throw new IOException("the network is not in the jar");
                }
                singing = new Singing(new Ear(net), new Taste(taste));
            } catch (IOException e) {
                Canta.LOG.error("The mod cannot tell singing from talking: any voice will do", e);
                singing = new Singing(null, null);
            }
            listener = new Listener(singing);
            listener.start();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (listener != null) {
                listener.end();
            }
            listener = null;
            singing = null;
            who = null;
            present = heard = false;
            KEYS.clear();
        });
    }

    public static boolean debug() {
        return debug;
    }

    // ------------------------------------------------------------------ from the voice chat

    /** The voice chat is on the server. */
    public static void present(boolean is) {
        present = is;
    }

    public static boolean present() {
        return present;
    }

    /** Is this the one to listen to? */
    public static boolean wanted(UUID id) {
        return id.equals(who);
    }

    /** 20 ms of her voice: 960 samples at 48 kHz. */
    public static void sound(short[] samples) {
        heard = true;
        Listener l = listener;
        if (l != null) {
            l.add(samples);
        }
    }

    // ------------------------------------------------------------------ from the game

    public static void key(UUID id, boolean down) {
        if (down) {
            KEYS.add(id);
        } else {
            KEYS.remove(id);
        }
    }

    public static boolean key(UUID id) {
        return KEYS.contains(id);
    }

    /** Every tick: who is to be listened to now (null = nobody), and her meter. */
    public static void tick(MinecraftServer server, @Nullable UUID singer) {
        if (singer == null ? who != null : !singer.equals(who)) {
            who = singer;
            heard = false;
            if (listener != null) {
                listener.clear();
            }
        }
        Singing s = singing;
        if (s != null) {
            Settings set = Settings.get();
            s.threshold = (float) set.threshold;
            s.onlySinging = set.onlySinging;
            s.greenAfter = (float) set.greenAfter;
            s.redAfter = (float) set.redAfter;
            s.key = singer != null && key(singer);
        }
        if (singer != null && ++meterTimer >= 2) {
            meterTimer = 0;
            ServerPlayer p = server.getPlayerList().getPlayer(singer);
            if (p != null) {
                Net.send(p, new Net.Meter(level(), (int) Math.round(Settings.get().threshold), key(singer) ? Singing.SONG : hears()));
            }
        }
    }

    /** Is the light green for her: has she been singing (or holding the key) for a moment, and not stopped for longer than she may? */
    public static boolean sings() {
        Singing s = singing;
        return who != null && s != null && s.on();
    }

    public static int hears() {
        Singing s = singing;
        return s == null ? Singing.SILENCE : s.hears();
    }

    /** From 0 to 100. */
    public static int level() {
        Singing s = singing;
        return s == null ? 0 : Math.round(s.level());
    }

    /** Has anything come from her since she became the singer? */
    public static boolean heardSomething() {
        UUID id = who;
        return heard || id != null && key(id);
    }

    public static String describe() {
        Singing s = singing;
        UUID id = who;
        return (id != null && key(id) ? "key, " : "") + (s == null ? "deaf" : s.describe());
    }

}
