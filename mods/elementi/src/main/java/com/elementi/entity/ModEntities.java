package com.elementi.entity;

import com.elementi.Elementi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Fire's ball, water's wave, gas's cloud. */
public final class ModEntities {
    private ModEntities() {
    }

    public static final EntityType<FireballEntity> FIREBALL = register("palla_di_fuoco",
            EntityType.Builder.<FireballEntity>of(FireballEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(2).fireImmune().noLootTable());
    public static final EntityType<WaveEntity> WAVE = register("onda",
            EntityType.Builder.<WaveEntity>of(WaveEntity::new, MobCategory.MISC).sized(1.0F, 2.6F).clientTrackingRange(8).updateInterval(20).fireImmune().noLootTable());
    public static final EntityType<GasCloud> GAS = register("nube",
            EntityType.Builder.<GasCloud>of(GasCloud::new, MobCategory.MISC).sized(1.0F, 1.0F).clientTrackingRange(8).updateInterval(4).fireImmune().noLootTable());

    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Elementi.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
    }
}
