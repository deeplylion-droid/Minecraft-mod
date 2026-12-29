package com.elementi;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** One kind of particle for each element, plus steam and flies. */
public final class ModParticles {
    private ModParticles() {
    }

    public static final SimpleParticleType EMBER = reg("brace");
    public static final SimpleParticleType STEAM = reg("vapore");
    public static final SimpleParticleType DROP = reg("goccia");
    public static final SimpleParticleType CLOD = reg("foglia");
    public static final SimpleParticleType PUFF = reg("soffio");
    public static final SimpleParticleType SPARK = reg("scossa");
    public static final SimpleParticleType GAS = reg("gas");
    public static final SimpleParticleType FLY = reg("mosca");

    private static SimpleParticleType reg(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Elementi.id(name), FabricParticleTypes.simple(true));
    }

    public static void init() {
    }
}
