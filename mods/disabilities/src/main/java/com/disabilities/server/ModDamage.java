package com.disabilities.server;

import com.disabilities.Disabilities;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** Damage types (data/disabilities/damage_type): they give their own death messages. */
public final class ModDamage {
    private ModDamage() {
    }

    public static final ResourceKey<DamageType> BLEEDING = ResourceKey.create(Registries.DAMAGE_TYPE, Disabilities.id("bleeding"));
    public static final ResourceKey<DamageType> SUNBURN = ResourceKey.create(Registries.DAMAGE_TYPE, Disabilities.id("sunburn"));
    /** Gigantism: head against the ceiling. */
    public static final ResourceKey<DamageType> BONK = ResourceKey.create(Registries.DAMAGE_TYPE, Disabilities.id("bonk"));
    /** Alien hand: slapped by your own hand. */
    public static final ResourceKey<DamageType> SLAP = ResourceKey.create(Registries.DAMAGE_TYPE, Disabilities.id("slap"));
    /** Diabetes: far too much sugar in the blood. */
    public static final ResourceKey<DamageType> HYPERGLYCEMIA = ResourceKey.create(Registries.DAMAGE_TYPE, Disabilities.id("hyperglycemia"));
}
