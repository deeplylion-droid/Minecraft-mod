package com.troll;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Glitch pixels, the invisible king's footprints, the antivirus' shield shards. */
public final class ModParticles {
    private ModParticles() {
    }

    public static final SimpleParticleType GLITCH = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Troll.id("glitch"),
            FabricParticleTypes.simple(true));
    public static final SimpleParticleType STEP = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Troll.id("glitch_step"),
            FabricParticleTypes.simple(true));
    public static final SimpleParticleType SHIELD = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Troll.id("shield"),
            FabricParticleTypes.simple(true));

    public static void init() {
    }
}
