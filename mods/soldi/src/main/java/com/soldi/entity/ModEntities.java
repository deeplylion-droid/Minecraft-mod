package com.soldi.entity;

import com.soldi.Soldi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The tax collector. */
public final class ModEntities {
    private ModEntities() {
    }

    private static final ResourceKey<EntityType<?>> COLLECTOR_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Soldi.id("esattore"));
    public static final EntityType<Collector> COLLECTOR = Registry.register(BuiltInRegistries.ENTITY_TYPE, COLLECTOR_KEY,
            EntityType.Builder.<Collector>of(Collector::new, MobCategory.MISC).sized(0.6F, 1.9F).eyeHeight(1.65F).clientTrackingRange(6).updateInterval(1)
                    .noSave().fireImmune().build(COLLECTOR_KEY));

    public static void init() {
    }
}
