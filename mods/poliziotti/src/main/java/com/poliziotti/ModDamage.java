package com.poliziotti;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** The mod's damage types (data/poliziotti/damage_type/*.json, all with "scaling": "never": the same on every difficulty). */
public final class ModDamage {
    private ModDamage() {
    }

    /** A crook's punch. */
    public static final ResourceKey<DamageType> PUNCH = key("punch");
    /** A crook's baseball bat. */
    public static final ResourceKey<DamageType> BAT = key("bat");
    /** The golden taser, on a player. */
    public static final ResourceKey<DamageType> TASER = key("taser");
    /** The electric baton, on a player. */
    public static final ResourceKey<DamageType> SHOCK = key("shock");
    /** The stale donut breaks a tooth. */
    public static final ResourceKey<DamageType> TOOTH = key("tooth");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Poliziotti.id(name));
    }
}
