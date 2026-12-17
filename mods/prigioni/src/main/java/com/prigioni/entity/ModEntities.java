package com.prigioni.entity;

import com.prigioni.Prigioni;
import com.prigioni.defense.Turret;
import com.prigioni.npc.Bandit;
import com.prigioni.npc.Guard;
import com.prigioni.npc.Npc;
import com.prigioni.npc.Prisoner;
import com.prigioni.npc.Worker;
import com.prigioni.vehicle.Vehicle;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The mod's entities. */
public final class ModEntities {
    private ModEntities() {
    }

    public static final EntityType<Prisoner> PRISONER = register("prisoner",
            EntityType.Builder.of(Prisoner::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10));
    public static final EntityType<Guard> GUARD = register("guard",
            EntityType.Builder.of(Guard::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10));
    public static final EntityType<Worker> WORKER = register("worker",
            EntityType.Builder.of(Worker::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10));
    public static final EntityType<Bandit> BANDIT = register("bandit",
            EntityType.Builder.of(Bandit::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10));
    public static final EntityType<Turret> TURRET = register("turret",
            EntityType.Builder.<Turret>of(Turret::new, MobCategory.MISC).sized(0.9F, 1.3F).clientTrackingRange(10).updateInterval(2));
    public static final EntityType<Vehicle> VEHICLE = register("vehicle",
            EntityType.Builder.<Vehicle>of(Vehicle::new, MobCategory.MISC).sized(2.8F, 3.2F).clientTrackingRange(16).updateInterval(1));
    public static final EntityType<Nuke> NUKE = register("nuke",
            EntityType.Builder.<Nuke>of(Nuke::new, MobCategory.MISC).sized(0.9F, 0.9F).clientTrackingRange(16).updateInterval(1));

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Prigioni.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(PRISONER, Npc.npcAttributes());
        FabricDefaultAttributeRegistry.register(GUARD, Guard.attributes());
        FabricDefaultAttributeRegistry.register(WORKER, Npc.npcAttributes());
        FabricDefaultAttributeRegistry.register(BANDIT, Bandit.attributes());
    }
}
