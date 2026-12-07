package com.natale.world;

import com.natale.Natale;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import com.natale.entity.ModEntities;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Reindeer live in the snowy biomes and in the taigas. Stardust ore is a new ore in every overworld biome
 * (data/natale/worldgen); candy ore takes copper's place (the vanilla copper features are overridden in
 * data/minecraft/worldgen/feature).
 */
public final class Spawns {
    private Spawns() {
    }

    public static final ResourceKey<PlacedFeature> STARDUST_ORE = ResourceKey.create(Registries.PLACED_FEATURE, Natale.id("ore_stardust"));
    public static final ResourceKey<PlacedFeature> STARDUST_ORE_BURIED = ResourceKey.create(Registries.PLACED_FEATURE, Natale.id("ore_stardust_buried"));

    public static void init() {
        SpawnPlacements.register(ModEntities.REINDEER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    BlockState below = level.getBlockState(pos.below());
                    boolean ground = below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(Blocks.SNOW_BLOCK) || below.is(BlockTags.DIRT);
                    return ground && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos, 0) > 8);
                });
        BiomeModifications.addSpawn(BiomeSelectors.includeByKey(Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.GROVE, Biomes.SNOWY_SLOPES,
                Biomes.ICE_SPIKES, Biomes.TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA),
                MobCategory.CREATURE, ModEntities.REINDEER, 12, 3, 6);
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, STARDUST_ORE);
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, STARDUST_ORE_BURIED);
    }
}
