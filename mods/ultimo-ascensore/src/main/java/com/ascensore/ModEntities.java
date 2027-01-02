package com.ascensore;

import com.ascensore.people.Persona;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private ModEntities() {
    }

    public static final EntityType<Persona> PERSONA;

    static {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Ascensore.id("persona"));
        PERSONA = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<Persona>of(Persona::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F)
                .fireImmune().clientTrackingRange(8).updateInterval(1).noSave().noLootTable().build(key));
    }

    public static void init() {
    }
}
