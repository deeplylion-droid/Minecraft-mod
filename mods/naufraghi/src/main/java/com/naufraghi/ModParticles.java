package com.naufraghi;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
    private ModParticles() {
    }

    /** A streak of wind and rain flying flat (the storm). */
    public static final SimpleParticleType WIND_STREAK = register("wind_streak", false);
    /** A droplet of spray carried by the wind. */
    public static final SimpleParticleType SPRAY = register("spray", false);
    /** A bit of palm leaf tumbling in the gale. */
    public static final SimpleParticleType FLYING_LEAF = register("flying_leaf", false);
    /** A twinkle on something precious (a rare shell on the sand, the pearl). */
    public static final SimpleParticleType SHINE = register("shine", false);
    /** A red spark falling from a flare. */
    public static final SimpleParticleType FLARE_SPARK = register("flare_spark", true);

    private static SimpleParticleType register(String name, boolean always) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Naufraghi.id(name), FabricParticleTypes.simple(always));
    }

    public static void init() {
    }
}
