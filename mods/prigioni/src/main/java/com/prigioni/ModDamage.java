package com.prigioni;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** The mod's damage types (data/prigioni/damage_type, all with "scaling": "never"). */
public final class ModDamage {
    private ModDamage() {
    }

    /** A bullet (rifle, armed guard, turret, bandit's pistol). */
    public static final ResourceKey<DamageType> SHOT = key("shot");
    /** The electric fence and the lasers. */
    public static final ResourceKey<DamageType> ELECTRIC = key("electric");
    /** The bomb. */
    public static final ResourceKey<DamageType> NUKE = key("nuke");
    /** A baton. */
    public static final ResourceKey<DamageType> BATON = key("baton");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Prigioni.id(name));
    }

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type, @Nullable Entity direct, @Nullable Entity owner) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), direct, owner);
    }

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type));
    }
}
