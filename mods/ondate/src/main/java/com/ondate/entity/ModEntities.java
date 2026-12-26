package com.ondate.entity;

import com.ondate.Ondate;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The two creatures of the abyss that come with the mod. */
public final class ModEntities {
    private ModEntities() {
    }

    /** About 3 blocks long, a head as wide as a door. */
    public static final EntityType<Anglerfish> RANA_PESCATRICE = register("rana_pescatrice",
            EntityType.Builder.<Anglerfish>of(Anglerfish::new, MobCategory.MONSTER).sized(1.5F, 1.4F).eyeHeight(0.8F).clientTrackingRange(8).updateInterval(1).noLootTable());
    /** The mantle and the head; its arms are longer (see {@link ColossalSquid#ARMS}). */
    public static final EntityType<ColossalSquid> CALAMARO_COLOSSALE = register("calamaro_colossale",
            EntityType.Builder.<ColossalSquid>of(ColossalSquid::new, MobCategory.MONSTER).sized(2.2F, 2.2F).eyeHeight(1.1F).clientTrackingRange(12).updateInterval(1).noLootTable());

    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Ondate.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(RANA_PESCATRICE, Anglerfish.createAttributes());
        FabricDefaultAttributeRegistry.register(CALAMARO_COLOSSALE, ColossalSquid.createAttributes());
    }
}
