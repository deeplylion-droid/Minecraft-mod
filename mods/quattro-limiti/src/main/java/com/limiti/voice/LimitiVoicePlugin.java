package com.limiti.voice;

import com.limiti.Limiti;
import com.limiti.Sided;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EntitySoundPacketEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.LocationalSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.SoundPacketEvent;
import de.maxhenkel.voicechat.api.events.StaticSoundPacketEvent;

import java.util.UUID;

/**
 * Simple Voice Chat plugin (loaded only when the voice chat is installed): the mute's microphone
 * is cut on the server, the deaf receive no voices, and the blind see an echo of whoever talks.
 */
public final class LimitiVoicePlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return Limiti.MODID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, event -> {
            VoicechatConnection sender = event.getSenderConnection();
            if (sender != null && VoiceGate.MUTE.contains(sender.getPlayer().getUuid())) {
                event.cancel();
            }
        });
        registration.registerEvent(EntitySoundPacketEvent.class, LimitiVoicePlugin::deaf);
        registration.registerEvent(LocationalSoundPacketEvent.class, LimitiVoicePlugin::deaf);
        registration.registerEvent(StaticSoundPacketEvent.class, LimitiVoicePlugin::deaf);
        registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, event -> {
            UUID who = event.getEntityId();
            if (who != null && Sided.voiceHeard != null) {
                Sided.voiceHeard.accept(who);
            }
        });
        Limiti.LOGGER.info("Simple Voice Chat found: the mute can't talk and the deaf can't hear");
    }

    private static void deaf(SoundPacketEvent<?> event) {
        VoicechatConnection receiver = event.getReceiverConnection();
        if (receiver != null && VoiceGate.DEAF.contains(receiver.getPlayer().getUuid())) {
            event.cancel();
        }
    }
}
