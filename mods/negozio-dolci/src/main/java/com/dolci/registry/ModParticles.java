package com.dolci.registry;

import com.dolci.DolciMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, DolciMod.MODID);

    /** A banknote that flutters down (the rich customer, the money rain). */
    public static final RegistryObject<SimpleParticleType> BANKNOTE = PARTICLES.register("banknote", () -> new SimpleParticleType(true));
    /** A little square of coloured paper (dancing, the rival shop opening). */
    public static final RegistryObject<SimpleParticleType> CONFETTI = PARTICLES.register("confetti", () -> new SimpleParticleType(true));

    private ModParticles() {
    }
}
