package com.naufraghi.entity;

import com.naufraghi.Naufraghi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private ModEntities() {
    }

    public static final EntityType<Assembly> ASSEMBLY = register("assembly",
            EntityType.Builder.<Assembly>of(Assembly::new, MobCategory.MISC).sized(0.8F, 1.2F).clientTrackingRange(8).updateInterval(5));
    public static final EntityType<WaterFilter> WATER_FILTER = register("water_filter",
            EntityType.Builder.<WaterFilter>of(WaterFilter::new, MobCategory.MISC).sized(1.3F, 1.3F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Sail> SAIL = register("sail",
            EntityType.Builder.<Sail>of(Sail::new, MobCategory.MISC).sized(0.9F, 3.0F).clientTrackingRange(16).updateInterval(5));
    public static final EntityType<Anchor> ANCHOR = register("anchor",
            EntityType.Builder.<Anchor>of(Anchor::new, MobCategory.MISC).sized(0.9F, 0.8F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<RainCatcher> RAIN_CATCHER = register("rain_catcher",
            EntityType.Builder.<RainCatcher>of(RainCatcher::new, MobCategory.MISC).sized(1.1F, 1.5F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Crate> CRATE = register("crate",
            EntityType.Builder.<Crate>of(Crate::new, MobCategory.MISC).sized(0.95F, 0.8F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Grill> GRILL = register("grill",
            EntityType.Builder.<Grill>of(Grill::new, MobCategory.MISC).sized(1.0F, 0.7F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<FishTrap> FISH_TRAP = register("fish_trap",
            EntityType.Builder.<FishTrap>of(FishTrap::new, MobCategory.MISC).sized(0.9F, 0.7F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Parasol> PARASOL = register("parasol",
            EntityType.Builder.<Parasol>of(Parasol::new, MobCategory.MISC).sized(0.35F, 2.6F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Debris> DEBRIS = register("debris",
            EntityType.Builder.<Debris>of(Debris::new, MobCategory.MISC).sized(0.8F, 0.5F).clientTrackingRange(10).updateInterval(2));
    public static final EntityType<HookEntity> HOOK = register("hook",
            EntityType.Builder.<HookEntity>of(HookEntity::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1));
    public static final EntityType<ThrownSpear> THROWN_SPEAR = register("thrown_spear",
            EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4)
                    .updateInterval(20));
    public static final EntityType<Boomerang> BOOMERANG = register("boomerang",
            EntityType.Builder.<Boomerang>of(Boomerang::new, MobCategory.MISC).noLootTable().sized(0.6F, 0.3F).clientTrackingRange(8).updateInterval(1));
    public static final EntityType<Raft> RAFT = register("raft",
            EntityType.Builder.<Raft>of(Raft::new, MobCategory.MISC).sized(1.0F, 0.5F).clientTrackingRange(16).updateInterval(1));

    public static final EntityType<Shark> SHARK = register("shark",
            EntityType.Builder.<Shark>of(Shark::new, MobCategory.WATER_CREATURE).sized(2.4F, 1.35F).eyeHeight(0.8F).clientTrackingRange(12).notInPeaceful()
                    .updateInterval(2));

    public static final EntityType<Anaconda> ANACONDA = register("anaconda",
            EntityType.Builder.<Anaconda>of(Anaconda::new, MobCategory.MONSTER).sized(1.0F, 0.62F).eyeHeight(0.4F).clientTrackingRange(10)
                    .notInPeaceful().updateInterval(1));

    public static final EntityType<Jellyfish> JELLYFISH = register("jellyfish",
            EntityType.Builder.<Jellyfish>of(Jellyfish::new, MobCategory.WATER_AMBIENT).sized(0.65F, 0.85F).eyeHeight(0.5F).clientTrackingRange(10));

    public static final EntityType<Crab> CRAB = register("crab",
            EntityType.Builder.<Crab>of(Crab::new, MobCategory.CREATURE).sized(0.8F, 0.45F).eyeHeight(0.4F).clientTrackingRange(8));
    public static final EntityType<Seagull> SEAGULL = register("seagull",
            EntityType.Builder.<Seagull>of(Seagull::new, MobCategory.CREATURE).sized(0.6F, 0.6F).eyeHeight(0.5F).clientTrackingRange(10));

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Naufraghi.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SHARK, Shark.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(CRAB, Crab.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(ANACONDA, Anaconda.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(JELLYFISH, Jellyfish.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SEAGULL, Seagull.createAttributes());
    }
}
