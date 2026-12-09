package com.dolci.client.sound;

import java.util.function.Predicate;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** A looping sound that follows an entity while a condition holds (the disco while dancing). */
public class LoopSound extends AbstractTickableSoundInstance {
    private final Entity entity;
    private final Predicate<Entity> keep;
    private final float full;
    private int fade;

    public LoopSound(SoundEvent sound, Entity entity, Predicate<Entity> keep, float volume) {
        super(sound, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.entity = entity;
        this.keep = keep;
        this.full = volume;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01F;
        this.x = entity.getX();
        this.y = entity.getY();
        this.z = entity.getZ();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        if (entity.isRemoved()) {
            stop();
            return;
        }
        x = entity.getX();
        y = entity.getY() + entity.getBbHeight() * 0.5;
        z = entity.getZ();
        if (keep.test(entity)) {
            fade = Math.min(10, fade + 2);
        } else {
            fade--;
            if (fade <= 0) {
                stop();
                return;
            }
        }
        volume = full * fade / 10.0F;
    }
}
