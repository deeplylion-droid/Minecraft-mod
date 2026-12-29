package com.catena;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Sparks, broken links, and what comes out of somebody who could not hold it. */
public final class ModParticles {
    private ModParticles() {
    }

    public static final SimpleParticleType SPARK = reg("scintilla");
    public static final SimpleParticleType LINK = reg("maglia");
    public static final SimpleParticleType STINK = reg("puzza");
    public static final SimpleParticleType FLY = reg("mosca");

    private static SimpleParticleType reg(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Catena.id(name), FabricParticleTypes.simple(false));
    }

    public static void init() {
    }
}
