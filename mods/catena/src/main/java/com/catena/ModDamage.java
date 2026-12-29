package com.catena;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** The ways to get hurt of the mod (data/catena/damage_type). */
public final class ModDamage {
    private ModDamage() {
    }

    /** The other one died. */
    public static final ResourceKey<DamageType> TIED = key("legato");
    /** Tripped up by somebody's chain. */
    public static final ResourceKey<DamageType> TRIP = key("sgambetto");
    /** The electric chain. */
    public static final ResourceKey<DamageType> SHOCK = key("scossa");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Catena.id(name));
    }
}
