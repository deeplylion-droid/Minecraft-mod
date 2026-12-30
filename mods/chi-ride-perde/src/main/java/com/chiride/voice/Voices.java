package com.chiride.voice;

import com.chiride.ChiRide;
import com.chiride.config.Settings;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/**
 * The microphones of the players. The voice chat gives their sound from its own thread ({@link #sound}); a couple of threads
 * of the mod listen to it ({@link Laugher}); the game asks who laughed ({@link #laugh}) and for a piece of what was said
 * ({@link #tape}). No class of the voice chat in here: the mod works without it (then there are only the accusations).
 */
public final class Voices {
    private Voices() {
    }

    /** What the voice chat can do for the mod (null = there is no voice chat). */
    interface Chat {
        /** Everybody hears this (48 kHz). */
        void play(short[] clip);
    }

    /** He is laughing now. */
    public record Laugh(UUID who, int percent, String why) {
    }

    /** He has just finished saying something. */
    public record Sentence(UUID who, short[] clip) {
    }

    private static volatile @Nullable Chat chat;
    private static volatile boolean deaf = true;
    private static volatile Set<UUID> wanted = Set.of();
    private static volatile float speed = 1.0F;
    private static volatile boolean sentences;
    private static final Map<UUID, One> PEOPLE = new ConcurrentHashMap<>();
    /** How each talks: kept as long as the server runs (also from the rehearsal to the match). */
    private static final Map<UUID, Habits> HABITS = new ConcurrentHashMap<>();
    private static final Queue<Laugh> LAUGHS = new ConcurrentLinkedQueue<>();
    private static final Queue<Sentence> SENTENCES = new ConcurrentLinkedQueue<>();
    private static final List<Listening> THREADS = new ArrayList<>();
    private static @Nullable Smile smile;
    private static boolean debug;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            debug = Boolean.getBoolean("chiride.debug") || Files.exists(FabricLoader.getInstance().getGameDir().resolve("chiride.debug"));
            Ear ear = null;
            try (InputStream net = Voices.class.getResourceAsStream("/chiride/orecchio.bin"); InputStream weights = Voices.class.getResourceAsStream("/chiride/riso.bin")) {
                if (net == null || weights == null) {
                    throw new IOException("the networks are not in the jar");
                }
                ear = new Ear(net);
                smile = new Smile(weights);
                deaf = false;
            } catch (IOException e) {
                ChiRide.LOG.error("The mod cannot hear laughs: only accusations will work", e);
                smile = null;
                deaf = true;
            }
            int n = Math.max(1, Math.min(3, Runtime.getRuntime().availableProcessors() / 3));
            for (int i = 0; i < n; i++) {
                Listening t = new Listening(i, n, ear == null ? null : i == 0 ? ear : new Ear(ear));
                THREADS.add(t);
                t.start();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            THREADS.forEach(Listening::end);
            THREADS.clear();
            PEOPLE.clear();
            HABITS.clear();
            LAUGHS.clear();
            SENTENCES.clear();
            wanted = Set.of();
            speed = 1.0F;
            sentences = false;
            chat = null;
        });
    }

    public static boolean debug() {
        return debug;
    }

    // ------------------------------------------------------------------ from the voice chat

    static void chat(@Nullable Chat c) {
        chat = c;
    }

    /** Is this one listened to? */
    static boolean wanted(UUID id) {
        return wanted.contains(id);
    }

    /** 1 = the voices as they are; more = helium; less = an ogre. */
    static float speed() {
        return speed;
    }

    /** 20 ms of his voice: 960 samples at 48 kHz. */
    static void sound(UUID id, short[] samples) {
        One o = PEOPLE.get(id);
        if (o != null) {
            o.add(samples);
        }
    }

    // ------------------------------------------------------------------ from the game

    /** Simple Voice Chat is on the server. */
    public static boolean present() {
        return chat != null;
    }

    /** Can it tell a laugh? */
    public static boolean hears() {
        return present() && !deaf;
    }

    /** Every tick: who is to be listened to now, and who is judged in another way than the others. */
    public static void listenTo(Set<UUID> who, java.util.function.Function<UUID, Severity> severity) {
        if (!who.equals(wanted)) {
            wanted = Set.copyOf(who);
            PEOPLE.keySet().retainAll(who);
            int i = 0;
            for (UUID id : who) {
                int turn = i++;
                PEOPLE.computeIfAbsent(id, x -> new One(x, turn, smile, HABITS.computeIfAbsent(x, y -> new Habits())));
            }
        }
        Settings s = Settings.get();
        for (One o : PEOPLE.values()) {
            Severity v = severity.apply(o.id);
            o.ears.threshold = (float) s.loud;
            o.ears.sure = v.sure;
            o.ears.looks = v.looks;
            o.ears.opinion = v.opinion;
            o.ears.pause = (float) s.pause;
        }
    }

    public static @Nullable Laugh laugh() {
        return LAUGHS.poll();
    }

    /** Nothing that was said until now counts. */
    public static void forget() {
        LAUGHS.clear();
        SENTENCES.clear();
        for (One o : PEOPLE.values()) {
            o.forget = true;
        }
    }

    /** From now on, when somebody finishes a sentence it is put aside ({@link #sentence}). */
    public static void sentences(boolean on) {
        if (sentences != on) {
            sentences = on;
            SENTENCES.clear();
        }
    }

    public static @Nullable Sentence sentence() {
        return SENTENCES.poll();
    }

    public static void speed(float s) {
        speed = s;
    }

    /** How near he is to laughing, 0-1. */
    public static float meter(UUID id) {
        One o = PEOPLE.get(id);
        return o == null ? 0.0F : o.ears.meter();
    }

    /** How much like a laugh the last seconds were, 0-100 (-1 = nothing was heard). */
    public static int percent(UUID id, float seconds) {
        One o = PEOPLE.get(id);
        if (o == null || deaf || !o.heard) {
            return -1;
        }
        return o.ears.percent(o.ears.peak(seconds));
    }

    /** The others have said that he had not laughed (+), or that the mod missed one (-): next time it will know better. */
    public static void lesson(UUID id, float much) {
        HABITS.computeIfAbsent(id, x -> new Habits()).lesson(much);
    }

    /** How loud, 0-100. */
    public static float level(UUID id) {
        One o = PEOPLE.get(id);
        return o == null ? 0.0F : o.ears.level();
    }

    public static boolean talks(UUID id) {
        One o = PEOPLE.get(id);
        return o != null && o.ears.voice();
    }

    public static boolean laughing(UUID id) {
        One o = PEOPLE.get(id);
        return o != null && o.ears.laughing();
    }

    /** Has anything ever come from his microphone? */
    public static boolean heard(UUID id) {
        One o = PEOPLE.get(id);
        return o != null && o.heard;
    }

    /** The last seconds he said (48 kHz; empty = nothing). */
    public static short[] tape(UUID id, float seconds) {
        One o = PEOPLE.get(id);
        return o == null ? new short[0] : o.tape.last(seconds);
    }

    public static void play(short[] clip) {
        Chat c = chat;
        if (c != null && clip.length > 0) {
            c.play(clip);
        }
    }

    public static String describe(UUID id) {
        One o = PEOPLE.get(id);
        return o == null ? "nobody" : o.ears.describe();
    }

    /** The shape of a recording, for the referee's screen: {@code n} numbers from 0 to 100. */
    public static byte[] shape(short[] clip, int n) {
        byte[] out = new byte[n];
        for (int i = 0; i < n && clip.length > 0; i++) {
            int a = (int) ((long) clip.length * i / n);
            int b = Math.max(a + 1, (int) ((long) clip.length * (i + 1) / n));
            double e = 0.0;
            for (int k = a; k < b && k < clip.length; k++) {
                e += (double) clip[k] * clip[k];
            }
            out[i] = (byte) Math.min(100.0, Math.sqrt(e / (b - a)) / 90.0);
        }
        return out;
    }

    // ------------------------------------------------------------------ the listening

    /** One player. */
    private static final class One {
        /** 20 ms at 48 kHz. */
        private static final int FRAME = 960;
        /** Not more than this waits to be heard (the machine was busy): the oldest is thrown away. */
        private static final int MOST = 40;

        final UUID id;
        final int turn;
        final Laugher ears;
        final Tape tape = new Tape();
        private final Down down = new Down();
        private final java.util.ArrayDeque<short[]> waiting = new java.util.ArrayDeque<>();
        volatile boolean heard;
        volatile boolean forget;
        /** When the next silence is due (nanoseconds). */
        private long due;
        /** 20 ms steps of silence in a row, and of voice since he began to talk. */
        private int silence = 1000;
        private int talk;

        One(UUID id, int turn, @Nullable Smile smile, Habits habits) {
            this.id = id;
            this.turn = turn;
            this.ears = new Laugher(smile, habits);
        }

        void add(short[] samples) {
            this.heard = true;
            this.tape.add(samples);
            synchronized (this.waiting) {
                this.waiting.addLast(samples);
                while (this.waiting.size() > MOST) {
                    this.waiting.removeFirst();
                }
            }
        }

        /** One step (on its listening thread). False = there was nothing to do. */
        boolean step(@Nullable Ear ear, long now) {
            if (this.forget) {
                this.forget = false;
                this.ears.forget();
                this.talk = 0;
            }
            short[] next;
            int left;
            synchronized (this.waiting) {
                next = this.waiting.pollFirst();
                left = this.waiting.size();
            }
            if (next != null) {
                this.due = now + 60_000_000L;
                for (int at = 0; at + FRAME <= next.length; at += FRAME) {
                    if (this.ears.frame(this.down.sample(next, at, FRAME), left > 10 ? null : ear)) {
                        LAUGHS.add(new Laugh(this.id, this.ears.percent(this.ears.score()), this.ears.describe()));
                    }
                    this.follow();
                }
                return true;
            }
            if (now < this.due) {
                return false;
            }
            // nothing came for a while: that is silence too, 20 ms of it (after three seconds there is no need to go on)
            this.due = Math.max(this.due, now - 100_000_000L) + 20_000_000L;
            if (this.silence < 150) {
                this.ears.frame(null, ear);
                this.follow();
                return true;
            }
            return false;
        }

        /** Sentences: a second of voice at least, then half a second of silence. */
        private void follow() {
            if (this.ears.voice()) {
                this.talk += 1 + (this.silence > 0 ? 1 : 0);
                this.silence = 0;
                return;
            }
            this.silence++;
            if (this.silence == 22) {
                if (this.talk >= 40 && sentences && SENTENCES.size() < 8) {
                    SENTENCES.add(new Sentence(this.id, this.tape.last(Math.min(2.6F, this.talk * 0.02F + 0.1F))));
                }
                this.talk = 0;
            }
        }
    }

    private static final class Listening extends Thread {
        private final int index;
        private final int of;
        private final @Nullable Ear ear;
        private volatile boolean over;

        Listening(int index, int of, @Nullable Ear ear) {
            super("Chi Ride Perde: listening " + index);
            this.setDaemon(true);
            this.setPriority(Thread.NORM_PRIORITY - 1);
            this.index = index;
            this.of = of;
            this.ear = ear;
        }

        void end() {
            this.over = true;
            this.interrupt();
        }

        @Override
        public void run() {
            while (!this.over) {
                try {
                    boolean did = false;
                    long now = System.nanoTime();
                    for (One o : PEOPLE.values()) {
                        if (o.turn % this.of == this.index) {
                            did |= o.step(this.ear, now);
                        }
                    }
                    if (!did) {
                        Thread.sleep(PEOPLE.isEmpty() ? 100L : 8L);
                    }
                } catch (InterruptedException e) {
                    // the server is closing
                } catch (RuntimeException e) {
                    ChiRide.LOG.error("Listening stumbled", e);
                }
            }
        }
    }
}
