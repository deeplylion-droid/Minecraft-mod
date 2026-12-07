package com.natale.entity;

import com.natale.Natale;
import com.natale.boss.PoopBomb;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Every entity type of the mod. */
public final class ModEntities {
    private ModEntities() {
    }

    public static final EntityType<Reindeer> REINDEER = register("reindeer",
            EntityType.Builder.<Reindeer>of(Reindeer::new, MobCategory.CREATURE).sized(1.2F, 1.75F).eyeHeight(1.55F).passengerAttachments(1.40F).clientTrackingRange(10));
    public static final EntityType<Sleigh> SLEIGH = register("sleigh",
            EntityType.Builder.<Sleigh>of(Sleigh::new, MobCategory.MISC).sized(2.0F, 1.1F).clientTrackingRange(16).updateInterval(1));
    public static final EntityType<Gift> GIFT = register("gift",
            EntityType.Builder.<Gift>of(Gift::new, MobCategory.MISC).sized(0.62F, 0.55F).clientTrackingRange(10).updateInterval(2));
    public static final EntityType<HardSnowball> HARD_SNOWBALL = register("hard_snowball",
            EntityType.Builder.<HardSnowball>of(HardSnowball::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(6).updateInterval(10).noSave());
    public static final EntityType<BaubleBomb> BAUBLE_BOMB = register("bauble_bomb",
            EntityType.Builder.<BaubleBomb>of(BaubleBomb::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(10).noSave());
    public static final EntityType<StinkBomb> STINK_BOMB = register("stink_bomb",
            EntityType.Builder.<StinkBomb>of(StinkBomb::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(10).noSave());
    public static final EntityType<StarBolt> STAR_BOLT = register("star_bolt",
            EntityType.Builder.<StarBolt>of(StarBolt::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(10).updateInterval(1).noSave());
    public static final EntityType<PoopBomb> POOP_BOMB = register("poop_bomb",
            EntityType.Builder.<PoopBomb>of(PoopBomb::new, MobCategory.MISC).sized(0.8F, 0.8F).clientTrackingRange(12).updateInterval(1).noSave());

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Natale.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(REINDEER, Reindeer.createAttributes());
    }
}
