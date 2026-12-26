package com.soldi;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Money in the air. */
public final class ModParticles {
    private ModParticles() {
    }

    /** A banknote that flutters down. */
    public static final SimpleParticleType NOTE = reg("banconota");
    /** A coin that spins and falls. */
    public static final SimpleParticleType COIN = reg("moneta");

    private static SimpleParticleType reg(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Soldi.id(name), FabricParticleTypes.simple(true));
    }

    public static void init() {
    }
}
