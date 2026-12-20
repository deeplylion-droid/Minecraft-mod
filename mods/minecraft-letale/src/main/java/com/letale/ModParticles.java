package com.letale;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** The mod's particles (client.particle draws them, textures in assets/letale/textures/particle). */
public final class ModParticles {
    private ModParticles() {
    }

    /** Green gas of a pocket in the rock (and of the radiation cloud, faintly). */
    public static final SimpleParticleType GAS = register("gas");
    /** Dust and grit falling from a ceiling about to cave in. */
    public static final SimpleParticleType DUST = register("dust");
    /** A blue spark: the air is charged, lightning is about to strike. */
    public static final SimpleParticleType SPARK = register("spark");
    /** Foam at the mouth of a rabid animal. */
    public static final SimpleParticleType FOAM = register("foam");
    /** A green glowing mote of radiation. */
    public static final SimpleParticleType RADIATION = register("radiation");
    /** A drop of blood. */
    public static final SimpleParticleType BLOOD = register("blood");
    /** Vomit. */
    public static final SimpleParticleType VOMIT = register("vomit");
    /** Ash falling after the nuclear explosion. */
    public static final SimpleParticleType FALLOUT = register("fallout");
    /** A big puff of the mushroom cloud (seen from very far). */
    public static final SimpleParticleType MUSHROOM = register("mushroom");
    /** A fly that buzzes round who stinks. */
    public static final SimpleParticleType FLY = register("fly");

    private static SimpleParticleType register(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Letale.id(name), FabricParticleTypes.simple(true));
    }

    public static void init() {
    }
}
