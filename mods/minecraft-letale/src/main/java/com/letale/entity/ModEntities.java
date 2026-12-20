package com.letale.entity;

import com.letale.Letale;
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

    public static final EntityType<WebBall> WEB_BALL = register("web_ball",
            EntityType.Builder.<WebBall>of(WebBall::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(10).noSave());
    public static final EntityType<LightningFlask> LIGHTNING_FLASK = register("lightning_flask",
            EntityType.Builder.<LightningFlask>of(LightningFlask::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(6).updateInterval(10).noSave());
    /** A piece fallen off a leper. */
    public static final EntityType<LeperPiece> LEPER_PIECE = register("leper_piece",
            EntityType.Builder.<LeperPiece>of(LeperPiece::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(8).updateInterval(2).noSave());

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Letale.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
    }
}
