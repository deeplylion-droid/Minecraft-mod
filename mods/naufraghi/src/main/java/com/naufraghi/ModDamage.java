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

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Naufraghi.id(name));
    }
}
