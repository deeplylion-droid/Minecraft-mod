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
    /** A big soft puff of spray (the whale's blow, the foam where it falls): seen from far away. */
    public static final SimpleParticleType WHALE_MIST = register("whale_mist", true);
    /** A big drop of sea water thrown up by the whale: it flies and falls back. */
    public static final SimpleParticleType WHALE_DROP = register("whale_drop", true);
    /** A small patch of foam where the whale's body parts the water. */
    public static final SimpleParticleType WHALE_FOAM = register("whale_foam", true);

    private static SimpleParticleType register(String name, boolean always) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Naufraghi.id(name), FabricParticleTypes.simple(always));
    }

    public static void init() {
    }
}
