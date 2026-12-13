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

    /** Flat on the back after a banana peel. */
    public static final ResourceKey<DamageType> SLIP = key("slip");
    /** A sea urchin under a bare foot. */
    public static final ResourceKey<DamageType> URCHIN = key("urchin");
    /** A hand caught in a giant clam. */
    public static final ResourceKey<DamageType> CLAM = key("clam");
    /** A coconut thrown by a monkey. */
    public static final ResourceKey<DamageType> MONKEY = key("monkey");
    /** Something blown about by the storm. */
    public static final ResourceKey<DamageType> STORM = key("storm");

    /** The wave of the tide blade. */
    public static final ResourceKey<DamageType> TIDE = key("tide");
    /** A pirate's musket ball. */
    public static final ResourceKey<DamageType> MUSKET = key("musket");
    /** A cannonball from the pirate ship. */
    public static final ResourceKey<DamageType> CANNON = key("cannon");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Naufraghi.id(name));
    }
}
