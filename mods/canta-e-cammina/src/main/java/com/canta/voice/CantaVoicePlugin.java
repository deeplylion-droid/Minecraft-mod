package com.canta.voice;

import com.canta.Canta;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Simple Voice Chat plugin (loaded only when the voice chat is installed): the singer's voice also goes to {@link Microphone}. */
public final class CantaVoicePlugin implements VoicechatPlugin {
    private volatile @Nullable VoicechatServerApi api;
    private @Nullable OpusDecoder decoder;
    private @Nullable UUID of;

    @Override
    public String getPluginId() {
        return Canta.ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, e -> {
            this.api = e.getVoicechat();
            Microphone.present(true);
            Canta.LOG.info("Simple Voice Chat found: the singer's microphone moves everybody");
        });
        registration.registerEvent(VoicechatServerStoppedEvent.class, e -> {
            this.api = null;
            Microphone.present(false);
        });
        registration.registerEvent(MicrophonePacketEvent.class, this::heard);
    }

    private synchronized void heard(MicrophonePacketEvent event) {
        VoicechatConnection from = event.getSenderConnection();
        VoicechatServerApi a = this.api;
        if (a == null || from == null || !Microphone.wanted(from.getPlayer().getUuid())) {
            return;
        }
        UUID id = from.getPlayer().getUuid();
        if (this.decoder == null || !id.equals(this.of)) {
            this.decoder = a.createDecoder();
            this.of = id;
        }
        byte[] packet = event.getPacket().getOpusEncodedData();
        if (packet == null || packet.length == 0) {
            // she let go of the button (or the voice chat closed the microphone): the next words are a new sentence
            this.decoder.resetState();
            return;
        }
        short[] samples = this.decoder.decode(packet);
        if (samples != null) {
            Microphone.sound(samples);
        }
    }
}
