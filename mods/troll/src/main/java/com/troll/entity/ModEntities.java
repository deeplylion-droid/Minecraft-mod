package com.troll.entity;

import com.troll.Troll;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The sharks: the hostile ones of the flooded arena, and the friends the creature calls. */
public final class ModEntities {
    private ModEntities() {
    }

    private static final ResourceKey<EntityType<?>> SHARK_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Troll.id("squalo"));

    /** Its real size comes from its stage (see {@link Shark#getDefaultDimensions}). */
    public static final EntityType<Shark> SHARK = Registry.register(BuiltInRegistries.ENTITY_TYPE, SHARK_KEY,
            EntityType.Builder.<Shark>of(Shark::new, MobCategory.MISC).sized(0.7F, 0.6F).clientTrackingRange(10).updateInterval(2).noLootTable().build(SHARK_KEY));

    public static void init() {
        FabricDefaultAttributeRegistry.register(SHARK, Shark.createAttributes());
    }
}
