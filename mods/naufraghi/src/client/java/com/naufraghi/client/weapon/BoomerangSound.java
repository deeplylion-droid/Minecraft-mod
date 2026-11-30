package com.naufraghi.client.weapon;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.Boomerang;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import java.util.Set;

/** The whirr of a flying boomerang, following it. */
public class BoomerangSound extends AbstractTickableSoundInstance {
    private final Boomerang boomerang;
    private final Set<Integer> playing;

    public BoomerangSound(Boomerang boomerang, Set<Integer> playing) {
        super(ModSounds.BOOMERANG_WHIRR, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.boomerang = boomerang;
        this.playing = playing;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.8F;
        this.x = boomerang.getX();
        this.y = boomerang.getY();
        this.z = boomerang.getZ();
    }

    @Override
    public void tick() {
        if (this.boomerang.isRemoved()) {
            this.playing.remove(this.boomerang.getId());
            this.stop();
            return;
        }
        this.x = this.boomerang.getX();
        this.y = this.boomerang.getY();
        this.z = this.boomerang.getZ();
        this.pitch = 0.9F + 0.25F * (float) Math.min(1.0, this.boomerang.getDeltaMovement().length());
    }
}
