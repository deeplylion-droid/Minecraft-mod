package com.letale;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** The mod's damage types (data/letale/damage_type/*.json, all with "scaling": "never": the same on every difficulty). */
public final class ModDamage {
    private ModDamage() {
    }

    public static final ResourceKey<DamageType> NUKE = key("nuke");
    public static final ResourceKey<DamageType> RADIATION = key("radiation");
    public static final ResourceKey<DamageType> SNIPER = key("sniper");
    public static final ResourceKey<DamageType> RIFLE = key("rifle");
    public static final ResourceKey<DamageType> INFECTION = key("infection");
    public static final ResourceKey<DamageType> BLEEDING = key("bleeding");
    public static final ResourceKey<DamageType> SPLINTERS = key("splinters");
    public static final ResourceKey<DamageType> LIGHTNING = key("lightning");
    public static final ResourceKey<DamageType> LEECHES = key("leeches");
    public static final ResourceKey<DamageType> CAVE_IN = key("cave_in");
    public static final ResourceKey<DamageType> GAS = key("gas");
    public static final ResourceKey<DamageType> RABID = key("rabid");
    public static final ResourceKey<DamageType> FOOD_POISONING = key("food_poisoning");
    public static final ResourceKey<DamageType> FEVER = key("fever");
    public static final ResourceKey<DamageType> BROKEN_LEG = key("broken_leg");
    public static final ResourceKey<DamageType> PILES = key("piles");
    public static final ResourceKey<DamageType> CALLUSES = key("calluses");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Letale.id(name));
    }

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type));
    }

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type, @Nullable Entity direct, @Nullable Entity cause) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), direct, cause);
    }

    /** Hurts with one of the mod's damage types (no immunity frames in the way of repeated small wounds). */
    public static boolean hurt(LivingEntity entity, ResourceKey<DamageType> type, float amount) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        entity.damageCooldownTime = 0;
        return entity.hurtServer(level, source(level, type), amount);
    }

    public static boolean hurt(LivingEntity entity, ResourceKey<DamageType> type, float amount, @Nullable Entity direct, @Nullable Entity cause) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        entity.damageCooldownTime = 0;
        return entity.hurtServer(level, source(level, type, direct, cause), amount);
    }
}
