package com.tsunami;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** The mod's particles (the client draws them; textures in assets/tsunami/textures/particle). */
public final class ModParticles {
    private ModParticles() {
    }

    /** A puff of white foam thrown off the crest of a wave. */
    public static final SimpleParticleType FOAM = register("foam");

    private static SimpleParticleType register(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Tsunami.id(name), FabricParticleTypes.simple(true));
    }

    public static void init() {
    }
}
