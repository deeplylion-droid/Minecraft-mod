package com.natale;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** The mod's particles (drawn by client.particle; only the client makes them, from the Fx packets). */
public final class ModParticles {
    private ModParticles() {
    }

    /** A scrap of coloured paper that flutters down, spinning (gifts, bombs, the victory). */
    public static final SimpleParticleType CONFETTI = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Natale.id("confetti"),
            FabricParticleTypes.simple(true));
    /** A twinkling sparkle in any colour (the elves' farts, the star wand, HO HO HO, the sleigh). */
    public static final SimpleParticleType GLITTER = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Natale.id("glitter"),
            FabricParticleTypes.simple(true));
    /** A soft puff that grows and drifts: green stink, or the grey storm cloud over the naughty elves. */
    public static final SimpleParticleType STINK = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Natale.id("stink"),
            FabricParticleTypes.simple(false));
    /** A lump of reindeer poop: flies off, falls and leaves a smear where it lands. */
    public static final SimpleParticleType POOP = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Natale.id("poop"),
            FabricParticleTypes.simple(true));

    public static void init() {
    }
}
