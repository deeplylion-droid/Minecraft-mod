package com.elementi.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/** Sounds in the player's ears (the HUD, the screens). */
public final class Sounds {
    private Sounds() {
    }

    private static @Nullable SoundInstance loop;

    public static void ui(SoundEvent event, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    /** One loop at a time (the drum roll of the lottery), until {@link #stopLoop}. */
    public static void loop(SoundEvent event, float volume) {
        stopLoop();
        loop = new SimpleSoundInstance(event.location(), SoundSource.UI, volume, 1.0F, SoundInstance.createUnseededRandom(), true, 0,
                SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true);
        Minecraft.getInstance().getSoundManager().play(loop);
    }

    public static void stopLoop() {
        if (loop != null) {
            Minecraft.getInstance().getSoundManager().stop(loop);
            loop = null;
        }
    }
}
