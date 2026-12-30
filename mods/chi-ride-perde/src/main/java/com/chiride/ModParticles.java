package com.chiride;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
    private ModParticles() {
    }

    public static final SimpleParticleType CONFETTI = add("coriandolo");
    /** "HA", "AH!": the laugh that comes out of him. */
    public static final SimpleParticleType HA = add("ah");
    public static final SimpleParticleType STINK = add("puzza");

    private static SimpleParticleType add(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, ChiRide.id(name), FabricParticleTypes.simple());
    }

    public static void init() {
    }
}
