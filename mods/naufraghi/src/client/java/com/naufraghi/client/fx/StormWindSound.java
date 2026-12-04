package com.naufraghi.client.fx;

import com.naufraghi.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** The howl of the storm: louder in the gusts, muffled under a roof. */
public class StormWindSound extends AbstractTickableSoundInstance {
    public StormWindSound() {
        super(ModSounds.STORM_WIND, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01F;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
    }

    @Override
    public void tick() {
        float s = StormFx.strength();
        if (s <= 0.0F) {
            this.stop();
            return;
        }
        float target = s * (0.4F + 0.6F * StormFx.gust()) * (0.35F + 0.65F * StormFx.exposure());
        this.volume += (target - this.volume) * 0.2F;
        this.pitch = 0.92F + 0.16F * StormFx.gust();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
