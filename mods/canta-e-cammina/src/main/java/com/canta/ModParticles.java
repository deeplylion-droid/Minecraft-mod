package com.canta;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
    private ModParticles() {
    }

    /** A note that floats up from the microphone. */
    public static final SimpleParticleType NOTE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Canta.id("nota"), FabricParticleTypes.simple());

    /** A tomato that the audience throws at the singer. */
    public static final SimpleParticleType TOMATO = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Canta.id("pomodoro"), FabricParticleTypes.simple());

    public static void init() {
    }
}
