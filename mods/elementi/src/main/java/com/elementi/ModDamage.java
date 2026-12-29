package com.elementi;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** The ways to get hurt of the mod (data/elementi/damage_type). */
public final class ModDamage {
    private ModDamage() {
    }

    // the powers
    public static final ResourceKey<DamageType> FIRE = key("fuoco");
    public static final ResourceKey<DamageType> WAVE = key("onda");
    public static final ResourceKey<DamageType> GUST = key("raffica");
    public static final ResourceKey<DamageType> BOLT = key("fulmine");
    public static final ResourceKey<DamageType> GAS = key("gas");
    public static final ResourceKey<DamageType> GAS_BOOM = key("gas_esploso");
    // the prices
    /** Fire in the rain. */
    public static final ResourceKey<DamageType> STEAM = key("vapore");
    /** Water in the Nether. */
    public static final ResourceKey<DamageType> DRY = key("asciutto");
    /** Too close to Thunder. */
    public static final ResourceKey<DamageType> SHOCK = key("scossa");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Elementi.id(name));
    }

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
        return level.damageSources().source(type);
    }

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type, @Nullable Entity by) {
        return by == null ? level.damageSources().source(type) : level.damageSources().source(type, by, by);
    }

    /** Hurts even right after another blow. */
    public static boolean hurt(ServerLevel level, LivingEntity target, DamageSource source, float damage) {
        target.damageCooldownTime = 0;
        return target.hurtServer(level, source, damage);
    }
}
