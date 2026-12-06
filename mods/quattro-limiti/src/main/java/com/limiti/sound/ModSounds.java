package com.limiti.sound;

import com.limiti.Limiti;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent CANE_TAP = register("cane_tap");
    public static final SoundEvent SONAR = register("sonar");
    public static final SoundEvent CLAP = register("clap");
    public static final SoundEvent STOMP = register("stomp");
    public static final SoundEvent KICK = register("kick");
    public static final SoundEvent PING = register("ping");
    public static final SoundEvent VICTORY = register("victory");

    private static SoundEvent register(String name) {
        Identifier id = Limiti.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
