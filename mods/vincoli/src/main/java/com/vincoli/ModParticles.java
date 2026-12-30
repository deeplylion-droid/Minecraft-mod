package com.vincoli;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
    private ModParticles() {
    }

    /** What the snail leaves behind: flat on the ground, it dries up. */
    public static final SimpleParticleType SLIME = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Vincoli.id("bava"), FabricParticleTypes.simple());

    public static void init() {
    }
}
