package com.poliziotti.entity;

import com.poliziotti.Poliziotti;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;

/** Every entity type of the mod. */
public final class ModEntities {
    private ModEntities() {
    }

    /** Same size as a villager. */
    public static final EntityType<Crook> CROOK = register("crook",
            EntityType.Builder.<Crook>of(Crook::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10));
    public static final EntityType<CardboardPrison> CARDBOARD_PRISON = register("cardboard_prison",
            EntityType.Builder.<CardboardPrison>of(CardboardPrison::new, MobCategory.MISC).sized(1.25F, 1.1F).clientTrackingRange(10).updateInterval(20));
    public static final EntityType<LaserCell> LASER_CELL = register("laser_cell",
            EntityType.Builder.<LaserCell>of(LaserCell::new, MobCategory.MISC).sized(2.5F, 2.75F).clientTrackingRange(10).updateInterval(20));
    public static final EntityType<PoliceDog> POLICE_DOG = register("police_dog",
            EntityType.Builder.<PoliceDog>of(PoliceDog::new, MobCategory.CREATURE).sized(0.6F, 0.85F).eyeHeight(0.68F).clientTrackingRange(10));
    public static final EntityType<PoliceChicken> POLICE_CHICKEN = register("police_chicken",
            EntityType.Builder.<PoliceChicken>of(PoliceChicken::new, MobCategory.CREATURE).sized(0.4F, 0.7F).eyeHeight(0.644F).clientTrackingRange(10));
    public static final EntityType<Graffiti> GRAFFITI = register("graffiti",
            EntityType.Builder.<Graffiti>of(Graffiti::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE));
    public static final EntityType<SmokeBombEntity> SMOKE_BOMB = register("smoke_bomb",
            EntityType.Builder.<SmokeBombEntity>of(SmokeBombEntity::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(6).updateInterval(10).noSave());

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Poliziotti.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(CROOK, Villager.createAttributes());
        FabricDefaultAttributeRegistry.register(POLICE_DOG, PoliceDog.createAttributes());
        FabricDefaultAttributeRegistry.register(POLICE_CHICKEN, Chicken.createAttributes());
    }
}
