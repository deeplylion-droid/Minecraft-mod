package com.naufraghi;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** Damage types of the mod (data/naufraghi/damage_type). */
public final class ModDamage {
    private ModDamage() {
    }

    /** A coconut falling on your head. */
    public static final ResourceKey<DamageType> COCONUT = key("coconut");
    /** No water for too long. */
    public static final ResourceKey<DamageType> DEHYDRATION = key("dehydration");
    /** The shark's jaws. */
    public static final ResourceKey<DamageType> SHARK = key("shark");
    /** A crab's pincer. */
    public static final ResourceKey<DamageType> PINCH = key("pinch");
    /** A thrown spear. */
    public static final ResourceKey<DamageType> SPEAR = key("spear");

    /** Too long in the sun. */
    public static final ResourceKey<DamageType> SUNSTROKE = key("sunstroke");

    /** A boomerang to the head. */
    public static final ResourceKey<DamageType> BOOMERANG = key("boomerang");
    /** Bleeding (the shark-tooth club). */
    public static final ResourceKey<DamageType> BLEEDING = key("bleeding");

    /** Squeezed by the anaconda's coils. */
    public static final ResourceKey<DamageType> CONSTRICTED = key("constricted");
    /** Digested inside the anaconda. */
    public static final ResourceKey<DamageType> DIGESTED = key("digested");
    /** Fighting from inside the anaconda (the player who was swallowed hits it). */
    public static final ResourceKey<DamageType> STRUGGLE = key("struggle");

    /** A jellyfish's sting. */
    public static final ResourceKey<DamageType> JELLYFISH = key("jellyfish");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Naufraghi.id(name));
    }
}
