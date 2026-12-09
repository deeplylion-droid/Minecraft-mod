package com.dolci.registry;

import com.dolci.DolciMod;
import com.dolci.npc.Customer;
import com.dolci.npc.RivalStall;
import com.dolci.npc.Seal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DolciMod.MODID);

    /** A customer sent by the director: a villager with a name, a character and sometimes a role. */
    public static final RegistryObject<EntityType<Customer>> CUSTOMER = ENTITIES.register("customer",
            () -> EntityType.Builder.<Customer>of(Customer::new, MobCategory.MISC).sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build("customer"));
    /** The rival's stall that opens across the street. */
    public static final RegistryObject<EntityType<RivalStall>> RIVAL_STALL = ENTITIES.register("rival_stall",
            () -> EntityType.Builder.<RivalStall>of(RivalStall::new, MobCategory.MISC).sized(3.0F, 2.6F).clientTrackingRange(10)
                    .updateInterval(40).fireImmune().build("rival_stall"));
    /** The inspector's seal on a piece of furniture or across a door. */
    public static final RegistryObject<EntityType<Seal>> SEAL = ENTITIES.register("seal",
            () -> EntityType.Builder.<Seal>of(Seal::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(10)
                    .updateInterval(200).fireImmune().build("seal"));

    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(CUSTOMER.get(), Customer.createAttributes().build());
    }

    private ModEntities() {
    }
}
