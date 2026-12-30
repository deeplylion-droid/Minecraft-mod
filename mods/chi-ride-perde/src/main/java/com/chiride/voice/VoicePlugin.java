package com.chiride.voice;

import com.chiride.ChiRide;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioPlayer;
import de.maxhenkel.voicechat.api.audiochannel.StaticAudioChannel;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerConnectedEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import de.maxhenkel.voicechat.api.opus.OpusEncoder;
import de.maxhenkel.voicechat.api.opus.OpusEncoderMode;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/**
 * Simple Voice Chat plugin (loaded only when the voice chat is installed): what the players say also goes to {@link Voices},
 * comes out changed when somebody breathed helium, and the referee's recordings are played to everybody.
 */
public final class VoicePlugin implements VoicechatPlugin, Voices.Chat {
    /** What each speaker needs. */
    private static final class Speaker {
        final OpusDecoder decoder;
        @Nullable OpusEncoder encoder;
        @Nullable Shift shift;
        float speed = 1.0F;

        Speaker(OpusDecoder decoder) {
            this.decoder = decoder;
        }
    }

    private volatile @Nullable VoicechatServerApi api;
    private final Map<UUID, Speaker> speakers = new ConcurrentHashMap<>();
    private final Map<UUID, VoicechatConnection> connected = new ConcurrentHashMap<>();
    private @Nullable AudioPlayer playing;

    @Override
    public String getPluginId() {
        return ChiRide.ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, e -> {
            this.api = e.getVoicechat();
            Voices.chat(this);
            ChiRide.LOG.info("Simple Voice Chat found: whoever laughs will be heard");
        });
        registration.registerEvent(VoicechatServerStoppedEvent.class, e -> {
            this.api = null;
            this.speakers.values().forEach(VoicePlugin::close);
            this.speakers.clear();
            this.connected.clear();
            Voices.chat(null);
        });
        registration.registerEvent(PlayerConnectedEvent.class, e -> this.connected.put(e.getConnection().getPlayer().getUuid(), e.getConnection()));
        registration.registerEvent(PlayerDisconnectedEvent.class, e -> {
            this.connected.remove(e.getPlayerUuid());
            close(this.speakers.remove(e.getPlayerUuid()));
        });
        registration.registerEvent(MicrophonePacketEvent.class, this::heard);
    }

    private static void close(@Nullable Speaker s) {
        if (s != null) {
            synchronized (s) {
                s.decoder.close();
                if (s.encoder != null) {
                    s.encoder.close();
                }
            }
        }
    }

    private void heard(MicrophonePacketEvent event) {
        VoicechatConnection from = event.getSenderConnection();
        VoicechatServerApi a = this.api;
        if (a == null || from == null) {
            return;
        }
        UUID id = from.getPlayer().getUuid();
        boolean wanted = Voices.wanted(id);
        float speed = Voices.speed();
        if (!wanted && speed == 1.0F) {
            return;
        }
        Speaker s = this.speakers.computeIfAbsent(id, x -> new Speaker(a.createDecoder()));
        synchronized (s) {
            if (s.decoder.isClosed()) {
                // his last packet, after he had gone
                this.speakers.remove(id, s);
                return;
            }
            byte[] packet = event.getPacket().getOpusEncodedData();
            if (packet == null || packet.length == 0) {
                // he let go of the button (or the voice chat closed the microphone): the next words are a new sentence
                s.decoder.resetState();
                if (s.encoder != null) {
                    s.encoder.resetState();
                }
                return;
            }
            short[] samples = s.decoder.decode(packet);
            if (samples == null) {
                return;
            }
            if (wanted) {
                Voices.sound(id, samples);
            }
            if (speed != 1.0F) {
                if (s.shift == null || s.speed != speed) {
                    s.shift = new Shift(speed);
                    s.speed = speed;
                }
                if (s.encoder == null) {
                    s.encoder = a.createEncoder(OpusEncoderMode.VOIP);
                }
                event.getPacket().setOpusEncodedData(s.encoder.encode(s.shift.change(samples)));
            } else {
                s.shift = null;
            }
        }
    }

    @Override
    public synchronized void play(short[] clip) {
        VoicechatServerApi a = this.api;
        if (a == null) {
            return;
        }
        if (this.playing != null) {
            this.playing.stopPlaying();
        }
        StaticAudioChannel channel = a.createStaticAudioChannel(UUID.randomUUID());
        if (channel == null) {
            return;
        }
        channel.setBypassGroupIsolation(true);
        this.connected.values().forEach(channel::addTarget);
        this.playing = a.createAudioPlayer(channel, a.createEncoder(OpusEncoderMode.AUDIO), clip);
        this.playing.startPlaying();
    }
}
