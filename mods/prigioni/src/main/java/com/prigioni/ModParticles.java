package com.prigioni;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** The mod's particles (client.particle draws them). */
public final class ModParticles {
    private ModParticles() {
    }

    /** A banknote fluttering down (money earned, a big pay-out, the bomb's deal). */
    public static final SimpleParticleType BANKNOTE = reg("banknote");
    /** A little star turning around the head of somebody stunned. */
    public static final SimpleParticleType STUN_STAR = reg("stun_star");
    /** A spark: electric fence, lasers, the turret's bullets on metal. */
    public static final SimpleParticleType SPARK = reg("spark");

    private static SimpleParticleType reg(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Prigioni.id(name), FabricParticleTypes.simple(true));
    }

    public static void init() {
    }
}
