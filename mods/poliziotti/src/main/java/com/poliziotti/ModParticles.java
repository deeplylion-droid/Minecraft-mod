package com.poliziotti;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.SimpleParticleType;

/** The mod's particles (client.particle draws them). */
public final class ModParticles {
    private ModParticles() {
    }

    /** A drop of the water pistol's jet: flies where it was shot and falls, splashes on what it meets. */
    public static final SimpleParticleType WATER_DROP = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Poliziotti.id("water_drop"),
            FabricParticleTypes.simple(true));
    /** A twinkle of gold: the millionaire's gadgets. */
    public static final SimpleParticleType GOLD_SPARKLE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Poliziotti.id("gold_sparkle"),
            FabricParticleTypes.simple(true));

    /** A puff of the smoke bomb's burst. */
    public static final SimpleParticleType SMOKE_PUFF = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Poliziotti.id("smoke_puff"),
            FabricParticleTypes.simple(true));
    /** The same puff for the cloud that stays (the cloud makes many each tick: the client keeps one in six). */
    public static final SimpleParticleType SMOKE_CLOUD = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Poliziotti.id("smoke_cloud"),
            FabricParticleTypes.simple(true));

    public static void init() {
    }
}
