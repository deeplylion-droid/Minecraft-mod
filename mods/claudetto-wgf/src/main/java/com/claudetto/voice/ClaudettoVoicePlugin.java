package com.claudetto.voice;

import com.claudetto.Claudetto;
import com.claudetto.brain.Brain;
import com.claudetto.config.Config;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioPlayer;
import de.maxhenkel.voicechat.api.audiochannel.EntityAudioChannel;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simple Voice Chat plugin (Simple Voice Chat creates it only when it is installed): he speaks from where he stands,
 * like a player, and he listens to the players near him. What they say is cut where they stop talking, written down
 * by ElevenLabs and given to his thinking.
 */
public final class ClaudettoVoicePlugin implements VoicechatPlugin, Voice.Backend {
    /** Silence that ends a sentence. */
    private static final long PAUSE_MS = 700;
    private static final int RATE = 48_000;
    /** Shorter than this is a cough or a key click. */
    private static final int MIN_SAMPLES = RATE * 6 / 10;
    private static final int MAX_SAMPLES = RATE * 20;
    /** Lines waiting to be said: more than this and the oldest are dropped (he talks too much). */
    private static final int MAX_WAITING = 3;

    private volatile @Nullable VoicechatServerApi api;
    private volatile @Nullable EntityAudioChannel channel;
    private volatile @Nullable Object channelEntity;
    private volatile @Nullable AudioPlayer playing;
    private final ExecutorService speaking = Executors.newSingleThreadExecutor(r -> daemon(r, "ClaudettoWGF voice"));
    private final ExecutorService listening = Executors.newFixedThreadPool(2, r -> daemon(r, "ClaudettoWGF listening"));
    private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(r -> daemon(r, "ClaudettoWGF listening clock"));
    private final Map<UUID, Utterance> talking = new ConcurrentHashMap<>();
    private final AtomicInteger waiting = new AtomicInteger();

    private static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }

    @Override
    public String getPluginId() {
        return Claudetto.MOD_ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, e -> {
            api = e.getVoicechat();
            channel = null;
            Voice.install(this);
            Claudetto.LOG.info("Simple Voice Chat found: he can speak and listen");
        });
        registration.registerEvent(VoicechatServerStoppedEvent.class, e -> {
            api = null;
            channel = null;
            talking.clear();
        });
        registration.registerEvent(MicrophonePacketEvent.class, this::heard);
        clock.scheduleAtFixedRate(this::endPauses, 200, 200, TimeUnit.MILLISECONDS);
    }

    // ---- speaking

    @Override
    public boolean say(String text) {
        if (api == null || Voice.bot() == null) return false;
        if (waiting.incrementAndGet() > MAX_WAITING) {
            waiting.decrementAndGet();
            return false;
        }
        speaking.submit(() -> {
            try {
                short[] samples = ElevenLabs.speak(text);
                play(samples);
            } catch (Exception e) {
                Claudetto.LOG.warn("He could not speak: {}", e.toString());
            } finally {
                waiting.decrementAndGet();
            }
        });
        return true;
    }

    /** Plays the samples from his position and waits until they are over (so two lines never overlap). */
    private void play(short[] samples) throws InterruptedException {
        VoicechatServerApi a = api;
        Object bot = Voice.bot();
        if (a == null || bot == null) return;
        EntityAudioChannel ch = channel;
        if (ch == null || ch.isClosed()) {
            ch = a.createEntityAudioChannel(UUID.randomUUID(), a.fromEntity(bot));
            if (ch == null) return;
            channel = ch;
            channelEntity = bot;
        } else if (channelEntity != bot) {
            // After a respawn he is a new entity: the voice follows the new one
            ch.updateEntity(a.fromEntity(bot));
            channelEntity = bot;
        }
        ch.setDistance((float) Config.get().distanza_voce);
        CountDownLatch done = new CountDownLatch(1);
        AudioPlayer player = a.createAudioPlayer(ch, a.createEncoder(), samples);
        player.setOnStopped(done::countDown);
        playing = player;
        player.startPlaying();
        // The line plays in real time: wait for it, with a margin
        done.await(samples.length * 1000L / RATE + 3000, TimeUnit.MILLISECONDS);
        playing = null;
    }

    @Override
    public void stop() {
        AudioPlayer p = playing;
        if (p != null) p.stopPlaying();
        talking.clear();
    }

    // ---- listening

    private static final class Utterance {
        final String name;
        final OpusDecoder decoder;
        short[] samples = new short[RATE * 4];
        int length;
        long last;
        double distance;

        Utterance(String name, OpusDecoder decoder) {
            this.name = name;
            this.decoder = decoder;
        }

        void add(short[] frame) {
            if (length + frame.length > samples.length) {
                short[] bigger = new short[Math.min(MAX_SAMPLES + frame.length, samples.length * 2)];
                System.arraycopy(samples, 0, bigger, 0, length);
                samples = bigger;
            }
            int n = Math.min(frame.length, samples.length - length);
            System.arraycopy(frame, 0, samples, length, n);
            length += n;
        }
    }

    private void heard(MicrophonePacketEvent event) {
        Config c = Config.get();
        if (!c.ascolta_in_vocale || !c.hasVoiceKey() || !c.hasAnthropicKey() || !Brain.isThinking() || Brain.isPaused()) return;
        VoicechatConnection from = event.getSenderConnection();
        // Groups are private calls: he does not listen to them
        if (from == null || from.isInGroup()) return;
        Object bot = Voice.bot();
        if (!(from.getPlayer().getPlayer() instanceof ServerPlayer speaker) || !(bot instanceof ServerPlayer me) || speaker == me) return;
        if (speaker.level() != me.level()) return;
        double distance = speaker.distanceTo(me);
        double range = c.distanza_voce * (event.getPacket().isWhispering() ? 0.5 : 1.0);
        if (distance > range) return;
        VoicechatServerApi a = api;
        if (a == null) return;
        Utterance u = talking.computeIfAbsent(speaker.getUUID(), id -> new Utterance(speaker.getPlainTextName(), a.createDecoder()));
        synchronized (u) {
            short[] frame = u.decoder.decode(event.getPacket().getOpusEncodedData());
            if (frame != null) u.add(frame);
            u.last = System.currentTimeMillis();
            u.distance = distance;
            if (u.length >= MAX_SAMPLES) finish(speaker.getUUID(), u);
        }
    }

    /** Every 200 ms: who stopped talking has finished a sentence. */
    private void endPauses() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Utterance> e : talking.entrySet()) {
            Utterance u = e.getValue();
            synchronized (u) {
                if (u.length > 0 && now - u.last > PAUSE_MS) finish(e.getKey(), u);
            }
        }
    }

    /** Called holding the utterance: sends what was said to be written down and starts a new one. */
    private void finish(UUID who, Utterance u) {
        int length = u.length;
        short[] samples = u.samples;
        String name = u.name;
        double distance = u.distance;
        u.samples = new short[RATE * 4];
        u.length = 0;
        u.decoder.resetState();
        if (length < MIN_SAMPLES) return;
        listening.submit(() -> {
            try {
                short[] small = ElevenLabs.downsample(samples, length);
                String text = ElevenLabs.transcribe(small);
                Brain.addListening(length / (double) RATE);
                if (!text.isBlank() && !text.matches("^[\\p{Punct}\\s]*$")) Brain.heard(name, text, distance);
            } catch (Exception e) {
                Claudetto.LOG.warn("Could not write down what {} said: {}", name, e.toString());
            }
        });
    }
}
