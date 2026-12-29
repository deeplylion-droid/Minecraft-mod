package com.catena.entity;

import com.catena.Catena;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The poop in flight. */
public final class ModEntities {
    private ModEntities() {
    }

    private static final ResourceKey<EntityType<?>> POOP_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Catena.id("cacca"));
    public static final EntityType<PoopProjectile> POOP = Registry.register(BuiltInRegistries.ENTITY_TYPE, POOP_KEY,
            EntityType.Builder.<PoopProjectile>of(PoopProjectile::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(10)
                    .noLootTable().build(POOP_KEY));

    public static void init() {
    }
}
